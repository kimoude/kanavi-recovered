import hashlib
import json
from pathlib import Path
import sys
import zipfile

APK_SHA256 = "3c5f8c15e9e1e992cdb39d09d4581406af2b03e98d3c7c135cc3ae79134e45b6"
PACK = "assets/content/kanavi-v5/bundled/"
MAGPIE = {"assets/magpie/" + name + ".png" for name in ("body", "wing", "pouch")}
ROOT = Path(__file__).resolve().parent / "app/src/main/assets"


def extract(apk):
    with apk.open("rb") as source:
        if hashlib.file_digest(source, "sha256").hexdigest() != APK_SHA256:
            raise ValueError("APK hash differs from the recorded presentation build")
    with zipfile.ZipFile(apk) as archive:
        def read(name):
            return json.loads(archive.read(PACK + name + ".json"))

        cards = {card["id"]: card for card in read("cards")["cards"]}
        days = read("curriculum")["days"]
        assert len(cards) == 110 and len(days) == 11 and all(len(day["cardIds"]) == 10 for day in days)
        assert sorted(card for day in days for card in day["cardIds"]) == sorted(cards)
        for locale in ("en", "ja", "vi", "zh-Hans", "zh-Hant"):
            assert set(read("locales/" + locale)["cards"]) == set(cards)
        voices = [row for row in read("voice-manifest")["entries"] if
                  (row["provider"], row["locale"], row["track"], row["status"])
                  == ("typecast", "ko", "sign", "READY")]
        assert sorted(row["cardId"] for row in voices) == sorted(cards)
        for path, sha in [(c["photo"], c["photoSha256"]) for c in cards.values()] + [
            (v["path"], v["fileSha256"]) for v in voices
        ]:
            assert hashlib.sha256(archive.read(PACK + path)).hexdigest() == sha
        assert MAGPIE.issubset(archive.namelist())
        for name in archive.namelist():
            if name.startswith(PACK) or name in MAGPIE:
                target = (ROOT / name.removeprefix("assets/")).resolve()
                if not target.is_relative_to(ROOT.resolve()):
                    raise ValueError("Invalid APK entry")
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(archive.read(name))
    print("Verified 110 photos, 110 pronunciation mappings, 11 days and 5 locales")


if __name__ == "__main__":
    extract(Path(sys.argv[1]))
