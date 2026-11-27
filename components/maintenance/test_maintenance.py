import contextlib
from collections import deque
from pathlib import Path
from tempfile import TemporaryDirectory
import threading
from types import SimpleNamespace
import unittest
from unittest.mock import patch

from maintenance import DISK_PATH, GIB, Maintenance, cpu_percent, cpu_ticks, disk_usage, memory_usage, overall_state


def state(cpu=31, memory=65, disk="normal", site="ok", api="ok"):
    return {"sampled_at": 123, "uptime_seconds": 300,
            "cpu": {"percent": cpu}, "memory": {"percent": memory},
            "disk": {"game": {"status": disk}, "system": {"status": "normal"}},
            "services": {"game_api": api, "website": site}}


class MaintenanceTests(unittest.TestCase):
    def test_proc_metrics(self):
        with TemporaryDirectory() as temp:
            proc = Path(temp)
            (proc / "stat").write_text("cpu 30 20 50 100 10 0 0 0 20 5\n")
            baseline = cpu_ticks(proc)
            (proc / "stat").write_text("cpu 40 30 60 125 15 0 0 0 25 8\n")
            self.assertEqual(cpu_percent(baseline, cpu_ticks(proc)), 50.0)
            self.assertIsNone(cpu_percent(baseline, (0, 0)))
            (proc / "meminfo").write_text("MemTotal: 8192 kB\nMemFree: 100 kB\nMemAvailable: 4096 kB\n")
            self.assertEqual(memory_usage(proc),
                             {"total_bytes": 8192 * 1024, "available_bytes": 4096 * 1024, "percent": 50})

    def test_reserved_space_is_not_free(self):
        with patch("maintenance.os.statvfs", return_value=SimpleNamespace(
                f_frsize=GIB, f_blocks=100, f_bfree=6, f_bavail=1)):
            self.assertEqual(disk_usage("/test")["available_bytes"], GIB)
            self.assertEqual(disk_usage("/test")["status"], "critical")

    def test_peak_and_sustained_load(self):
        values = [(0, state()), (15, state(cpu=98))]
        self.assertEqual(overall_state(values), ("normal", "none"))
        sustained = [(i, state(cpu=98)) for i in range(0, 121, 15)]
        self.assertEqual(overall_state(sustained), ("critical", "cpu_critical"))
        gap = [(i, state(cpu=98)) for i in (0, 60, 120)]
        self.assertEqual(overall_state(gap), ("normal", "none"))
        self.assertEqual(overall_state([(0, state(disk="critical"))]), ("critical", "game_disk_critical"))
        self.assertEqual(overall_state([(0, state(site="down"))]), ("attention", "website_down"))
        self.assertEqual(overall_state([(0, state(api="down"))]), ("critical", "game_api_down"))

    def test_expired_sample_is_never_reported_as_current(self):
        sampler = Maintenance.__new__(Maintenance)
        sampler.samples_lock = threading.Lock()
        sampler.samples = deque([(50, state())])
        with patch("maintenance.time.monotonic", return_value=100):
            self.assertEqual(sampler.summary(),
                             {"status": "no_data", "reason": "stale", "sampled_at": 123, "age_seconds": 50})

    def test_disk_usage_does_not_scan_symlinked_roots(self):
        sampler = Maintenance.__new__(Maintenance)
        with TemporaryDirectory() as temp:
            root = Path(temp)
            sampler.game_root = root / "game"
            sampler.game_root.mkdir()
            other = root / "other-project"
            other.mkdir()
            (sampler.game_root / "cache").symlink_to(other, target_is_directory=True)
            (sampler.game_root / "build").mkdir()
            (sampler.game_root / "build" / "data").write_bytes(b"x" * 4096)
            sample = sampler._directory_usage()
            self.assertIsNone(sample["groups"]["cache"])
            self.assertGreaterEqual(sample["groups"]["builds"], 4096)

    def test_failed_auth_stops_before_read(self):
        sampler = Maintenance.__new__(Maintenance)
        @contextlib.contextmanager
        def session():
            yield object()
        def deny(*_):
            raise PermissionError
        sampler.admin = SimpleNamespace(social=SimpleNamespace(_session=session), _require_admin=deny)
        with patch.object(sampler, "disk_details") as detail:
            self.assertRaises(PermissionError, sampler.read, "", DISK_PATH)
            detail.assert_not_called()


if __name__ == "__main__":
    unittest.main()
