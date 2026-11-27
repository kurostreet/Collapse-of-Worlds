"""Read-only host and service telemetry for authenticated game administrators."""

from collections import deque
from http.client import HTTPConnection, HTTPException
import os
from pathlib import Path
import subprocess
import threading
import time


SUMMARY_PATH = "/v1/social/admin/maintenance"
DISK_PATH = SUMMARY_PATH + "/disk"
MAINTENANCE_PATHS = (SUMMARY_PATH, DISK_PATH)
SAMPLE_SECONDS = 15
WINDOW_SECONDS = 15 * 60
STALE_SECONDS = 3 * SAMPLE_SECONDS
SUSTAINED_SECONDS = 2 * 60
DETAIL_CACHE_SECONDS = 60
GIB = 1024 ** 3


def cpu_ticks(proc):
    with (proc / "stat").open() as stream:
        rows = stream.readline().split()
    if rows[0] != "cpu" or len(rows) < 5:
        raise ValueError("Invalid /proc/stat")
    # Exclude guest/guest_nice, which are already included in user/nice.
    ticks = list(map(int, rows[1:9]))
    idle = ticks[3] + (ticks[4] if len(ticks) > 4 else 0)
    return sum(ticks), idle


def cpu_percent(previous, current):
    if previous is None or current is None:
        return None
    total = current[0] - previous[0]
    idle = current[1] - previous[1]
    if total <= 0 or idle < 0 or idle > total:
        return None
    return round(100 * (total - idle) / total, 1)


def memory_usage(proc):
    wanted = {"MemTotal:", "MemAvailable:"}
    values = {}
    with (proc / "meminfo").open() as stream:
        for row in stream:
            fields = row.split()
            if len(fields) >= 3 and fields[0] in wanted and fields[2] == "kB":
                values[fields[0]] = int(fields[1]) * 1024
    total = values.get("MemTotal:", 0)
    available = values.get("MemAvailable:", -1)
    if not 0 <= available <= total or total <= 0:
        raise ValueError("Invalid /proc/meminfo")
    return {"total_bytes": total, "available_bytes": available,
            "percent": round(100 * (total - available) / total, 1)}


def disk_usage(path):
    stats = os.statvfs(path)
    total = stats.f_blocks * stats.f_frsize
    available = stats.f_bavail * stats.f_frsize
    used = (stats.f_blocks - stats.f_bfree) * stats.f_frsize
    if total <= 0 or available < 0 or used < 0 or used + available <= 0:
        raise ValueError("Invalid filesystem capacity")
    # The game user cannot write into filesystem blocks reserved for root.
    percent = round(100 * used / (used + available), 1)
    if available <= GIB or percent >= 97:
        status = "critical"
    elif available <= 3 * GIB or percent >= 90:
        status = "attention"
    else:
        status = "normal"
    return {"total_bytes": total, "available_bytes": available,
            "percent": percent, "status": status}


def uptime_seconds(proc):
    with (proc / "uptime").open() as stream:
        uptime = int(float(stream.readline().split()[0]))
    if uptime < 0:
        raise ValueError("Invalid /proc/uptime")
    return uptime


def try_read(reader, path):
    try:
        return reader(path)
    except (OSError, IndexError, ValueError):
        return None


def probe(port, path, headers=None):
    connection = HTTPConnection("127.0.0.1", port, timeout=1.2)
    try:
        connection.request("GET", path, headers=headers or {})
        with connection.getresponse() as response:
            response.read(4096)
            return "ok" if response.status == 200 else "down"
    except (HTTPException, OSError):
        return "down"
    finally:
        connection.close()


def sustained(samples, usage, threshold):
    newest = samples[-1][0]
    later = newest
    for stamp, data in reversed(samples):
        metric = data[usage]
        percent = metric["percent"] if metric is not None else None
        if later - stamp > 2 * SAMPLE_SECONDS or percent is None or percent < threshold:
            return False
        if newest - stamp >= SUSTAINED_SECONDS:
            return True
        later = stamp
    return False


def overall_state(samples):
    latest = samples[-1][1]
    services = latest["services"]
    if services["game_api"] == "down":
        return "critical", "game_api_down"
    for key in ("game", "system"):
        disk = latest["disk"][key]
        if disk is not None and disk["status"] == "critical":
            return "critical", key + "_disk_critical"
    for usage, threshold in (("cpu", 97), ("memory", 95)):
        if sustained(samples, usage, threshold):
            return "critical", usage + "_critical"
    if services["website"] == "down":
        return "attention", "website_down"
    for key in ("game", "system"):
        disk = latest["disk"][key]
        if disk is not None and disk["status"] == "attention":
            return "attention", key + "_disk_attention"
    for usage, threshold in (("cpu", 85), ("memory", 80)):
        if sustained(samples, usage, threshold):
            return "attention", usage + "_attention"
    if (latest["cpu"]["percent"] is None or latest["memory"] is None
            or any(latest["disk"][key] is None for key in ("game", "system"))
            or latest["uptime_seconds"] is None):
        return "no_data", "incomplete"
    return "normal", "none"


class Maintenance:
    def __init__(self, admin, *, game_port, game_root=None, site_port=None,
                 site_host=None, proc=Path("/proc")):
        self.admin = admin
        self.game_port = game_port
        self.game_root = Path(game_root if game_root is not None else os.getenv("COLLAPSE_GAME_ROOT", "."))
        self.site_port = site_port if site_port is not None else int(os.getenv("COLLAPSE_SITE_PORT", "0"))
        site_host = site_host if site_host is not None else os.getenv("COLLAPSE_SITE_HOST")
        self.site_headers = {"Host": site_host, "X-Forwarded-Proto": "https"} if site_host else {}
        self.proc = proc
        self.samples = deque(maxlen=128)
        self.samples_lock = threading.Lock()
        self.details_lock = threading.Lock()
        self.details_until = 0.0
        self.details = None
        self.stop = threading.Event()
        self.monitor = threading.Thread(target=self._run, name="maintenance-monitor", daemon=True)
        self.monitor.start()

    def close(self):
        self.stop.set()
        self.monitor.join(timeout=3)

    def _run(self):
        previous = try_read(cpu_ticks, self.proc)
        if self.stop.wait(2):
            return
        while not self.stop.is_set():
            current = try_read(cpu_ticks, self.proc)
            stamp = time.monotonic()
            data = {
                "sampled_at": int(time.time()),
                "uptime_seconds": try_read(uptime_seconds, self.proc),
                "cpu": {"percent": cpu_percent(previous, current)},
                "memory": try_read(memory_usage, self.proc),
                "disk": {"game": try_read(disk_usage, self.game_root),
                         "system": try_read(disk_usage, Path("/"))},
                "services": {
                    "game_api": probe(self.game_port, "/v1/health"),
                    "website": (probe(self.site_port, "/support/api/public", self.site_headers)
                                if self.site_port else "unknown"),
                },
            }
            with self.samples_lock:
                self.samples.append((stamp, data))
                while self.samples[0][0] < stamp - WINDOW_SECONDS:
                    self.samples.popleft()
            previous = current
            self.stop.wait(max(0.0, SAMPLE_SECONDS - (time.monotonic() - stamp)))

    def summary(self):
        with self.samples_lock:
            samples = tuple(self.samples)
        if not samples:
            return {"status": "no_data", "reason": "initializing", "sampled_at": None}
        stamp, latest = samples[-1]
        age = max(0, int(time.monotonic() - stamp))
        if age >= STALE_SECONDS:
            return {"status": "no_data", "reason": "stale",
                    "sampled_at": latest["sampled_at"], "age_seconds": age}
        status, reason = overall_state(samples)
        history = [{"seconds_ago": max(0, int(stamp - past)), "percent": data["cpu"]["percent"]}
                   for past, data in samples]
        return {**latest, "status": status, "reason": reason, "age_seconds": age,
                "cpu": {**latest["cpu"], "history": history, "window_seconds": WINDOW_SECONDS}}

    def _directory_usage(self):
        # These are the only permitted roots. Neither path nor options come from the request.
        layout = {
            "cache": ("cache", "android-launcher/.gradle"),
            "logs": ("logs",),
            "builds": ("build", "artifacts", "android-launcher/build"),
        }
        paths = {}
        safe_root = self.game_root.resolve()
        device = safe_root.stat().st_dev
        for group, names in layout.items():
            enabled = []
            for name in names:
                path = self.game_root / name
                # A symlink in any component can point into an unrelated VDS project.
                try:
                    if (path.resolve(strict=False) == safe_root / name and path.is_dir()
                            and path.stat().st_dev == device):
                        enabled.append(str(path))
                except (OSError, RuntimeError):
                    continue
            paths[group] = enabled
        sizes = dict.fromkeys(layout)
        wanted = [path for group in paths.values() for path in group]
        if wanted:
            try:
                result = subprocess.run(
                    ["/usr/bin/du", "-s", "-x", "-B1", "--", *wanted],
                    capture_output=True, text=True, check=False, timeout=4,
                )
                if result.returncode == 0:
                    found = {path: int(size) for size, path in
                             (row.split("\t", 1) for row in result.stdout.splitlines())}
                    sizes.update({group: sum(found[path] for path in entries)
                                  for group, entries in paths.items()
                                  if entries and all(path in found for path in entries)})
            except (OSError, RuntimeError, ValueError, subprocess.TimeoutExpired):
                pass
        return {"sampled_at": int(time.time()), "groups": sizes,
                "disk": {"game": try_read(disk_usage, self.game_root),
                         "system": try_read(disk_usage, Path("/"))}}

    def disk_details(self):
        if not self.details_lock.acquire(blocking=False):
            return {"status": "pending"}
        try:
            if self.details is None or self.details_until <= time.monotonic():
                try:
                    self.details = self._directory_usage()
                except (OSError, RuntimeError):
                    self.details = {"sampled_at": int(time.time()), "groups": {}}
                self.details_until = time.monotonic() + DETAIL_CACHE_SECONDS
            return self.details
        finally:
            self.details_lock.release()

    def read(self, token, path):
        with self.admin.social._session() as db:
            self.admin._require_admin(db, token, int(time.time()))
        if path == DISK_PATH:
            return self.disk_details()
        return self.summary()
