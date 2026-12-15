"""lavoir-dialogues-tr veri setini analiz eder (veriyi değiştirmez)."""
import json
import re
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent / "data" / "lavoir-dialogues-tr"
TR_CHARS = re.compile(r"[çğıöşüÇĞİÖŞÜ]")
TR_WORDS = {"ve", "bir", "bu", "için", "ile", "mi", "ben", "çok", "ama", "değil", "var", "yok", "merhaba"}
EN_WORDS = {"the", "and", "is", "you", "with", "for", "this", "that"}

def first_user_text(r):
    return next(t["text"] for t in r["state"] if t["role"] == "user")

def main():
    print("=== BİRİMLER (etiketler) ===")
    for sch in sorted((ROOT / "schemas").glob("*.json")):
        s = json.loads(sch.read_text(encoding="utf-8"))
        print(f"\n[{s['workflow']}] {s['setting']}")
        for u, d in s["units"].items():
            print(f"   {u:22s} {d}")

    print("\n=== KAYIT SAYILARI / ALANLAR ===")
    total = Counter(); missing = Counter(); kinds = Counter(); styles = Counter()
    first_texts = Counter(); full_dupes = Counter(); gold_by_wf = defaultdict(Counter)
    no_tr_char = 0; en_like = 0; n = 0
    for f in sorted((ROOT / "data").rglob("*.jsonl")):
        split = f.parent.name
        for line in f.read_text(encoding="utf-8").splitlines():
            r = json.loads(line); n += 1
            total[(split, r["workflow"])] += 1
            kinds[r["kind"]] += 1; styles[r.get("style")] += 1
            for k in ("state", "gold", "target", "profile", "question"):
                if not r.get(k): missing[k] += 1
            txt = first_user_text(r)
            if not txt.strip(): missing["ilk_mesaj"] += 1
            first_texts[txt] += 1
            full_dupes[json.dumps(r["state"], ensure_ascii=False)] += 1
            gold_by_wf[(split, r["workflow"])][r["gold"]] += 1
            if not TR_CHARS.search(txt): no_tr_char += 1
            words = set(re.findall(r"\w+", txt.lower()))
            if len(words & EN_WORDS) >= 3 and len(words & TR_WORDS) == 0: en_like += 1

    for (split, wf), c in sorted(total.items()):
        print(f"{split:14s} {wf:22s} {c:6d}  gold: {dict(gold_by_wf[(split, wf)])}")
    print("TOPLAM:", n, "| kind:", dict(kinds))
    print("Eksik alanlar:", dict(missing) or "yok")
    print("Aynı ilk mesajı paylaşan kayıt:", sum(c for c in first_texts.values() if c > 1),
          "| benzersiz ilk mesaj:", len(first_texts))
    print("Tamamen aynı yazışma (state) tekrarı:", sum(c - 1 for c in full_dupes.values() if c > 1))
    print(f"Türkçe karaktersiz ilk mesaj: {no_tr_char} (%{100*no_tr_char/n:.1f}) | İngilizce görünen: {en_like}")
    print("Yazım stilleri:")
    for s, c in styles.most_common(): print(f"   {c:6d}  {s}")
    lens = [len(t.split()) for t in first_texts]
    print(f"İlk mesaj uzunluğu (kelime): min {min(lens)}, ort {sum(lens)/len(lens):.0f}, maks {max(lens)}")

if __name__ == "__main__":
    main()
