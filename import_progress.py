"""Import active V5 learning progress into a fresh recovered app through USB ADB."""

import argparse
from contextlib import closing
import json
from pathlib import Path
import shlex
import sqlite3
import subprocess
import tempfile
import xml.etree.ElementTree as ET

ORIGINAL = "app.gil.learning.v3preview"
RECOVERED = "app.kanavi.recovered"
DATABASE = "databases/curriculum-v5-qa.db"
LEVELS = ("easy", "medium", "hard")


def recover(db, curriculum):
    run, selected = db.execute("SELECT activeRunId, selectedDay FROM learning_meta_v5").fetchone()
    if selected not in curriculum:
        raise ValueError("Invalid selected day")
    state = {"day": selected}
    for day, day_id in db.execute(
        "SELECT day, dayRunId FROM day_runs_v5 WHERE runId=? AND lifecycleState='ACTIVE'", (run,)
    ):
        completed = db.execute(
            "SELECT difficulty, ordinal, outcome FROM slot_progress_v5 WHERE dayRunId=?", (day_id,)
        ).fetchall()
        expected = [(level, n) for level in LEVELS for n in range(1, 11)][:len(completed)]
        if {(level, ordinal) for level, ordinal, _ in completed} != set(expected):
            raise ValueError(f"Day {day} has nonconsecutive progress")
        state[f"count-{day}"] = len(completed)
        for level, ordinal, outcome in completed:
            if outcome not in (0, 1):
                raise ValueError(f"Invalid outcome for day {day}")
            state[f"outcome-{day}-{LEVELS.index(level) * 10 + ordinal - 1}"] = bool(outcome)
        for level, session in db.execute(
            "SELECT difficulty, sessionId FROM round_sessions_v5 WHERE dayRunId=?", (day_id,)
        ):
            cards = [row[0] for row in db.execute(
                "SELECT cardId FROM queue_items_v5 WHERE sessionId=? ORDER BY ordinal", (session,)
            )]
            if level not in LEVELS or sorted(cards) != sorted(curriculum[day]):
                raise ValueError(f"Unexpected queue for day {day}, {level}")
            state[f"order-{day}-{level.title()}"] = ",".join(cards)
            position = len(completed) - LEVELS.index(level) * 10
            if 0 <= position < 10:
                row = db.execute(
                    "SELECT draftsJson FROM queue_items_v5 WHERE sessionId=? AND ordinal=?",
                    (session, position + 1)
                ).fetchone()
                for locale, draft in json.loads(row[0]).items():
                    if locale in ("en", "ja", "vi", "zh-Hans", "zh-Hant") and isinstance(draft, str):
                        state[f"draft-{day}-{len(completed)}-{locale}"] = draft
    for day in curriculum:
        for level in reversed(LEVELS):
            order = state.get(f"order-{day}-{level.title()}")
            if order:
                state[f"last-{day}"] = order
                break
    return state


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--adb", default="adb")
    parser.add_argument("--apply", action="store_true", help="Write progress into a fresh recovered app")
    parser.add_argument("--archive", type=Path, help="Save a complete SQLite snapshot outside Git")
    args = parser.parse_args()
    root = Path(__file__).resolve().parent
    pack = root / "app/src/main/assets/content/kanavi-v5/bundled/curriculum.json"
    curriculum = {row["day"]: row["cardIds"] for row in json.loads(pack.read_bytes())["days"]}

    def adb(*command, **kwargs):
        return subprocess.run([args.adb, *command], check=True, capture_output=True, **kwargs).stdout

    adb("shell", "am", "force-stop", ORIGINAL)
    with tempfile.TemporaryDirectory() as tmp:
        path = Path(tmp) / "course.db"
        for suffix in ("", "-wal"):
            source = DATABASE + suffix
            if suffix and subprocess.run(
                [args.adb, "shell", "run-as", ORIGINAL, "test", "-f", source], capture_output=True
            ).returncode:
                continue
            Path(str(path) + suffix).write_bytes(adb("exec-out", "run-as", ORIGINAL, "cat", source))
        with closing(sqlite3.connect(path)) as db:
            state = recover(db, curriculum)
            if args.archive:
                if args.archive.suffix.lower() != ".db":
                    parser.error("--archive must end in .db")
                with args.archive.open("xb"):
                    pass
                try:
                    with closing(sqlite3.connect(args.archive)) as archive:
                        db.backup(archive)
                        if archive.execute("PRAGMA integrity_check").fetchall() != [("ok",)]:
                            raise ValueError("The archived database failed its integrity check")
                        if recover(archive, curriculum) != state:
                            raise ValueError("The archived database does not match the source progress")
                except BaseException:
                    args.archive.unlink()
                    raise
                print("Complete SQLite snapshot verified")
    total = sum(value for key, value in state.items() if key.startswith("count-"))
    print(f"Selected day: {state['day']}. Completed: {total}/330.")
    if not args.apply:
        return
    adb("shell", "am", "force-stop", RECOVERED)
    # The app is stopped, and the final rename happens only after the full XML is written.
    prefs = ET.Element("map")
    for key, value in state.items():
        if isinstance(value, bool):
            ET.SubElement(prefs, "boolean", name=key, value=str(value).lower())
        elif isinstance(value, int):
            ET.SubElement(prefs, "int", name=key, value=str(value))
        else:
            ET.SubElement(prefs, "string", name=key).text = value
    filename = "shared_prefs/learning.xml"
    command = (
        "mkdir -p shared_prefs && "
        f"test ! -e {filename} && "
        f"cat > {filename}.import && "
        f"mv {filename}.import {filename}"
    )
    # run-as launches sh with a single quoted script; stdin carries only the generated XML.
    remote = f"run-as {RECOVERED} sh -c {shlex.quote(command)}"
    try:
        adb("shell", "-T", remote, input=ET.tostring(prefs, encoding="utf-8", xml_declaration=True))
        stored = ET.fromstring(adb("exec-out", "run-as", RECOVERED, "cat", filename))
    except subprocess.CalledProcessError as error:
        raise SystemExit(error.stderr.decode(errors="replace").strip() or
                         "Import requires the recovered app with no existing learning preferences.") from None
    imported = {}
    for node in stored:
        value = node.text or ""
        if node.tag == "int":
            value = int(node.attrib["value"])
        elif node.tag == "boolean":
            value = node.attrib["value"] == "true"
        imported[node.attrib["name"]] = value
    if imported != state:
        raise ValueError("Imported progress failed read-back verification")
    print("Imported progress verified on the device")


if __name__ == "__main__":
    main()
