"""Versioned policy acceptance for the native Play client."""

import re
import time

from social_service import SocialError

VERSION = 1
PREFIX = "/v1/social/community/v1"
DIRECT = re.compile(r"/messages/[0-9A-Fa-f]{10}")
CONTENT = frozenset(("/chat", "/avatar", "/profile", "/profile/appearance"))


def is_ugc_path(path):
    suffix = path.removeprefix("/v1/social")
    return suffix in CONTENT or DIRECT.fullmatch(suffix) is not None


class CommunityConsent:
    def __init__(self, social):
        self.social = social
        with social._session(write=True) as db:
            db.execute("""
                CREATE TABLE IF NOT EXISTS community_acceptance (
                    profile_id TEXT PRIMARY KEY REFERENCES profiles(id) ON DELETE CASCADE,
                    version INTEGER NOT NULL,
                    accepted_at INTEGER NOT NULL
                ) WITHOUT ROWID
            """)

    def _viewer(self, token):
        self.social.require_online_session(token)
        return self.social.authenticate(token)

    def _accepted(self, viewer):
        with self.social._session() as db:
            row = db.execute(
                "SELECT version FROM community_acceptance WHERE profile_id = ?", (viewer,)
            ).fetchone()
        return row is not None and row[0] == VERSION

    def status(self, token):
        return {"version": VERSION, "accepted": self._accepted(self._viewer(token))}

    def accept(self, token, body):
        if type(body.get("version")) is not int or body["version"] != VERSION:
            raise SocialError(409, "invalid_community_version")
        viewer = self._viewer(token)
        with self.social._session(write=True) as db:
            if db.execute("SELECT 1 FROM profiles WHERE id = ?", (viewer,)).fetchone() is None:
                raise SocialError(401, "unauthorized")
            db.execute("""
                INSERT INTO community_acceptance(profile_id, version, accepted_at) VALUES (?, ?, ?)
                ON CONFLICT(profile_id) DO UPDATE SET
                    version=excluded.version, accepted_at=excluded.accepted_at
                WHERE community_acceptance.version <> excluded.version
            """, (viewer, VERSION, int(time.time())))
        return {"version": VERSION, "accepted": True}

    def require(self, viewer):
        if viewer is None or not self._accepted(viewer):
            raise SocialError(403, "community_policy_required")

    def report_message(self, token, body):
        viewer = self._viewer(token)
        message_id = body.get("message_id")
        if type(message_id) is not int or not 0 < message_id < 2**63:
            raise SocialError(400, "invalid_record_id")
        with self.social._session() as db:
            row = db.execute("""
                SELECT sender, text FROM messages
                WHERE id = ? AND room_code IS NULL AND (channel IS NOT NULL OR recipient = ?)
            """, (message_id, viewer)).fetchone()
        if row is None:
            raise SocialError(404, "message_not_found")
        evidence = f"Chat #{message_id}: " + row["text"]
        return self.social.moderation.submit_report(token, viewer, {
            "player_id": row["sender"], "reason": evidence[:240],
        })

    def dispatch(self, method, path, token, body):
        if method == "GET" and path == PREFIX + "/status":
            return 200, self.status(token)
        if method == "POST" and path == PREFIX + "/accept":
            return 200, self.accept(token, body())
        if method == "POST" and path == PREFIX + "/report-message":
            return 200, self.report_message(token, body())
        return None
