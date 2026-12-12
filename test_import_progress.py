"""Regression tests for importing only the active Room generation."""

import sqlite3
import unittest
from contextlib import closing

from import_progress import recover


class ProgressImportTest(unittest.TestCase):
    def test_imports_active_progress_and_original_card_order(self):
        cards = [f"day01-{n:02}" for n in range(1, 11)]
        with closing(sqlite3.connect(":memory:")) as db:
            db.executescript("""
                CREATE TABLE learning_meta_v5(activeRunId, selectedDay);
                CREATE TABLE day_runs_v5(runId, day, dayRunId, lifecycleState);
                CREATE TABLE slot_progress_v5(dayRunId, difficulty, ordinal, outcome);
                CREATE TABLE round_sessions_v5(dayRunId, difficulty, sessionId);
                CREATE TABLE queue_items_v5(sessionId, ordinal, cardId, draftsJson);
                INSERT INTO learning_meta_v5 VALUES ('run', 1);
                INSERT INTO day_runs_v5 VALUES ('run', 1, 'old', 'ARCHIVED'),
                    ('run', 1, 'new', 'ACTIVE');
                INSERT INTO slot_progress_v5 VALUES ('old', 'easy', 1, 1),
                    ('old', 'easy', 2, 1), ('new', 'easy', 1, 0);
                INSERT INTO round_sessions_v5 VALUES ('new', 'easy', 'session');
            """)
            db.executemany("INSERT INTO queue_items_v5 VALUES ('session', ?, ?, '{}')",
                           enumerate(reversed(cards), 1))
            db.execute("UPDATE queue_items_v5 SET draftsJson=? WHERE ordinal=2", ('{"en":"bakery"}',))
            state = recover(db, {1: cards})
            self.assertEqual(state["day"], 1)
            self.assertEqual(state["count-1"], 1)
            self.assertIs(state["outcome-1-0"], False)
            self.assertEqual(state["draft-1-1-en"], "bakery")
            self.assertEqual(state["order-1-Easy"], ",".join(reversed(cards)))
            db.execute("INSERT INTO slot_progress_v5 VALUES ('new', 'easy', 3, 1)")
            with self.assertRaisesRegex(ValueError, "nonconsecutive"):
                recover(db, {1: cards})


if __name__ == "__main__":
    unittest.main()
