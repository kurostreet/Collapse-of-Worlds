"""Public bilingual release notes and authenticated publication from the admin panel."""

import re
import time

from social_service import SocialError, account_token, email_session_hash


PUBLIC = "/v1/social/news"
ADMIN = "/v1/social/admin/news"
LIMIT = 20
VERSION = re.compile(r"[0-9][0-9A-Za-z.+-]{0,31}")
COPY_FIELDS = (("title", 100), ("title_en", 100), ("notes", 1000), ("notes_en", 1000))
SCHEMA = """
CREATE TABLE IF NOT EXISTS release_news (
    version_code INTEGER PRIMARY KEY CHECK (version_code BETWEEN 1 AND 2100000000),
    version_name TEXT NOT NULL,
    title TEXT NOT NULL,
    title_en TEXT NOT NULL,
    notes TEXT NOT NULL,
    notes_en TEXT NOT NULL,
    published_at INTEGER NOT NULL,
    revision INTEGER NOT NULL UNIQUE
)
"""


class ReleaseNews:
    def __init__(self, social):
        self.social = social
        with social._session(write=True) as db:
            db.execute(SCHEMA)

    def _require_admin(self, db, token, now):
        if not account_token(token):
            raise SocialError(401, "unauthorized")
        owner = self.social._email_session_owner(db, email_session_hash(token), now)
        if owner is None:
            raise SocialError(401, "unauthorized")
        if not self.social.admin._allowed(db, owner["id"], token):
            raise SocialError(403, "forbidden")

    @staticmethod
    def _feed(db):
        # New publications and edits can become unread even for an older version.
        items = db.execute("""
            SELECT version_code, version_name, title, title_en, notes, notes_en, published_at, revision
            FROM release_news ORDER BY revision DESC LIMIT ?
        """, (LIMIT,)).fetchall()
        return {"items": [dict(item) for item in items],
                "revision": items[0]["revision"] if items else 0}

    @staticmethod
    def _publication(data):
        version_code = data.get("version_code")
        version_name = data.get("version_name")
        revision = data.get("if_revision")
        if (type(version_code) is not int or not (1 <= version_code <= 2100000000)
                or not isinstance(version_name, str) or not VERSION.fullmatch(version_name)
                or type(revision) is not int or revision < 0):
            raise SocialError(400, "invalid_news")
        values = [version_name]
        for key, limit in COPY_FIELDS:
            value = data.get(key)
            if not isinstance(value, str) or not 1 <= len(value.strip()) <= limit:
                raise SocialError(400, "invalid_news")
            value = value.strip()
            if any("\ud800" <= char <= "\udfff" or (ord(char) < 32 and char not in "\n\r\t")
                   for char in value):
                raise SocialError(400, "invalid_news")
            values.append(value)
        return version_code, revision, values

    def _publish(self, token, body):
        with self.social._session(write=True) as db:
            now = int(time.time())
            self._require_admin(db, token, now)
            version_code, revision, values = self._publication(body())
            previous = db.execute("""
                SELECT version_name, title, title_en, notes, notes_en, revision
                FROM release_news WHERE version_code = ?
            """, (version_code,)).fetchone()
            # A retry of the same accepted request does not send a new notice.
            if previous is not None and list(previous)[:-1] == values:
                return self._feed(db)
            if revision != (previous["revision"] if previous is not None else 0):
                raise SocialError(409, "news_conflict")
            next_revision = db.execute("SELECT COALESCE(MAX(revision), 0) + 1 FROM release_news").fetchone()[0]
            db.execute("""
                INSERT INTO release_news
                    (version_code, version_name, title, title_en, notes, notes_en, published_at, revision)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(version_code) DO UPDATE SET
                    version_name = excluded.version_name, title = excluded.title,
                    title_en = excluded.title_en, notes = excluded.notes, notes_en = excluded.notes_en,
                    revision = excluded.revision
            """, (version_code, *values, now, next_revision))
            return self._feed(db)

    def dispatch(self, method, path, token, body):
        if method == "GET" and path in (PUBLIC, ADMIN):
            with self.social._session() as db:
                if path == ADMIN:
                    self._require_admin(db, token, int(time.time()))
                return 200, self._feed(db)
        if method == "POST" and path == ADMIN:
            if not account_token(token):
                raise SocialError(401, "unauthorized")
            return 200, self._publish(token, body)
        return None
