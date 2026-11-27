"""Carry a private native defeat signal from a room worker to its lobby."""

import hmac
import json
import os
import secrets
from pathlib import Path


MARKER = b"HL2COOP_MATCH_DEFEAT"
AFK_MARKER = b"HL2COOP_MATCH_AFK"
FILENAME = "match-end.json"
DEFEAT_SECONDS = 10.0


def payload(room, port, reason):
    return {"room_id": room, "port": port, "reason": reason}


class MatchDefeat:
    def __init__(self, directory, room, port):
        self.marker = directory / FILENAME
        self.room = room
        self.port = port
        self.nonce = secrets.token_hex(16).encode("ascii")
        # Compare the whole line so player- or console-prefixed text cannot match.
        self.signals = {
            MARKER + b" " + self.nonce: "defeat",
            AFK_MARKER + b" " + self.nonce: "afk",
        }
        self.reason = None
        self.deadline = None
        self.published = False

    def configure(self, path):
        with path.open("ab") as stream:
            stream.write(b"\nhl2sb_coop_match_nonce " + self.nonce + b"\n")

    def observe(self, raw, now, ready):
        if ready and self.deadline is None:
            for signal, reason in self.signals.items():
                if hmac.compare_digest(raw, signal):
                    self.reason = reason
                    self.deadline = now + DEFEAT_SECONDS
                    break
        return raw.replace(self.nonce, b"<redacted>")

    def publish_when_due(self, now):
        if self.published or self.deadline is None or now < self.deadline:
            return
        pending = self.marker.with_suffix(".tmp")
        fd = os.open(pending, os.O_WRONLY | os.O_CREAT | os.O_EXCL | os.O_NOFOLLOW, 0o600)
        with os.fdopen(fd, "w") as stream:
            json.dump(payload(self.room, self.port, self.reason), stream)
        pending.replace(self.marker)
        self.published = True


def defeated(directory, room, port):
    try:
        fd = os.open(Path(directory) / FILENAME, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
        with os.fdopen(fd, "rb") as stream:
            raw = stream.read(513)
        if len(raw) > 512:
            return False
        return json.loads(raw) in (payload(room, port, "defeat"), payload(room, port, "afk"))
    except (OSError, ValueError):
        return False
