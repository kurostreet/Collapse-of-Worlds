"""Check the terminal match timer and its origin validation."""

import json
from pathlib import Path
import tempfile
import unittest

from match_defeat import AFK_MARKER, FILENAME, MARKER, MatchDefeat, defeated, payload


class MatchDefeatTest(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.path = Path(self.directory.name)
        self.bridge = MatchDefeat(self.path, "GAME01", 28671)

    def test_only_a_ready_rooms_trusted_signal_starts_the_timer(self):
        signal = MARKER + b" " + self.bridge.nonce
        self.bridge.observe(signal, 0, ready=False)
        self.bridge.observe(MARKER + b" " + b"a" * 32, 1, ready=True)
        self.bridge.observe(b"player: " + signal, 2, ready=True)
        self.bridge.publish_when_due(100)
        self.assertFalse(defeated(self.path, "GAME01", 28671))

        redacted = self.bridge.observe(signal, 100, ready=True)
        self.assertEqual(redacted, MARKER + b" <redacted>")
        self.bridge.observe(signal, 109, ready=True)
        self.bridge.publish_when_due(109.99)
        self.assertFalse(defeated(self.path, "GAME01", 28671))
        self.bridge.publish_when_due(110)
        self.assertTrue(defeated(self.path, "GAME01", 28671))
        self.assertFalse(defeated(self.path, "GAME02", 28671))
        self.assertFalse(defeated(self.path, "GAME01", 28672))
        self.bridge.publish_when_due(111)
        self.assertTrue(defeated(self.path, "GAME01", 28671))

    def test_marker_reader_rejects_symlinks_and_invalid_payload(self):
        marker = self.path / FILENAME
        foreign = self.path / "foreign"
        foreign.write_text(json.dumps(payload("GAME01", 28671, "defeat")))
        marker.symlink_to(foreign)
        self.assertFalse(defeated(self.path, "GAME01", 28671))
        marker.unlink()
        marker.write_bytes(b"{" + b" " * 1024)
        self.assertFalse(defeated(self.path, "GAME01", 28671))

    def test_afk_uses_the_same_deadline_and_keeps_its_reason(self):
        self.bridge.observe(AFK_MARKER + b" " + self.bridge.nonce, 300, ready=True)
        self.bridge.observe(MARKER + b" " + self.bridge.nonce, 306, ready=True)
        self.bridge.publish_when_due(309)
        self.assertFalse(defeated(self.path, "GAME01", 28671))
        self.bridge.publish_when_due(310)
        self.assertEqual(json.loads((self.path / FILENAME).read_text())["reason"], "afk")
        self.assertTrue(defeated(self.path, "GAME01", 28671))


if __name__ == "__main__":
    unittest.main()
