"""Destek talebi veri setini doğrular, tekrarları ayıklar ve train/val olarak böler.

Girdi : ml/data/destek/ham/<ETIKET>_<n>.jsonl   satır: {"k": konu, "m": mesaj, "s": stil}
Çıktı : ml/data/destek/train.jsonl, val.jsonl  satır: {"konu", "mesaj", "etiket", "stil"}
        ml/data/destek/rapor.txt
"""
import json
import random
import re
import sys
from collections import Counter, defaultdict
from pathlib import Path

ML = Path(__file__).resolve().parent
DATA = ML / "data" / "destek"
HAM = DATA / "ham"

ETIKETLER = ["PAYMENT", "ACCOUNT", "BAN_APPEAL", "CONTENT", "TECHNICAL", "COMMUNITY", "SUGGESTION", "OTHER"]
KONU_MAKS = 120          # SupportTicket.subject kolon uzunluğu
VAL_ORANI = 0.15
BENZERLIK_ESIGI = 0.8    # karakter 3-gram Jaccard; üstü "neredeyse aynı" sayılır
TOHUM = 42


def normalize(s):
    return re.sub(r"\W+", " ", s.lower()).strip()


def trigramlar(s):
    s = normalize(s)
    return {s[i:i + 3] for i in range(len(s) - 2)}


def jaccard(a, b):
    return len(a & b) / len(a | b) if a and b else 0.0


def oku():
    kayitlar, hatalar = [], []
    for f in sorted(HAM.glob("*.jsonl")):
        etiket = f.stem.rsplit("_", 1)[0]
        if etiket not in ETIKETLER:
            hatalar.append(f"{f.name}: bilinmeyen etiket {etiket}")
            continue
        for no, satir in enumerate(f.read_text(encoding="utf-8").splitlines(), 1):
            if not satir.strip():
                continue
            try:
                r = json.loads(satir)
            except json.JSONDecodeError as e:
                hatalar.append(f"{f.name}:{no} JSON hatası: {e}")
                continue
            konu, mesaj, stil = r.get("k", "").strip(), r.get("m", "").strip(), r.get("s")
            if not konu or not mesaj:
                hatalar.append(f"{f.name}:{no} boş konu/mesaj")
            elif len(konu) > KONU_MAKS:
                hatalar.append(f"{f.name}:{no} konu {len(konu)} karakter (>{KONU_MAKS})")
            elif stil not in range(1, 11):
                hatalar.append(f"{f.name}:{no} geçersiz stil {stil}")
            else:
                kayitlar.append({"konu": konu, "mesaj": mesaj, "etiket": etiket, "stil": stil,
                                 "_yer": f"{f.name}:{no}"})
    return kayitlar, hatalar


def tekrar_ayikla(kayitlar, rapor):
    """Birebir aynı mesajları atar; farklı etiketle tekrar edenleri çelişki olarak raporlar."""
    gorulen, temiz = {}, []
    for r in kayitlar:
        anahtar = normalize(r["mesaj"])
        if anahtar in gorulen:
            onceki = gorulen[anahtar]
            tur = "ÇELİŞKİ" if onceki["etiket"] != r["etiket"] else "tekrar"
            rapor.append(f"  [{tur}] {r['_yer']} = {onceki['_yer']}: {r['mesaj'][:70]}")
            continue
        gorulen[anahtar] = r
        temiz.append(r)

    # neredeyse aynı mesajlar: farklı etiketliyse çelişki, aynı etiketliyse sadece bilgi
    gramlar = [trigramlar(r["mesaj"]) for r in temiz]
    atilacak = set()
    for i in range(len(temiz)):
        for j in range(i + 1, len(temiz)):
            if j in atilacak:
                continue
            if jaccard(gramlar[i], gramlar[j]) >= BENZERLIK_ESIGI:
                a, b = temiz[i], temiz[j]
                tur = "ÇELİŞKİ~" if a["etiket"] != b["etiket"] else "benzer"
                rapor.append(f"  [{tur}] {b['_yer']} ~ {a['_yer']}: {b['mesaj'][:70]}")
                atilacak.add(j)
    return [r for k, r in enumerate(temiz) if k not in atilacak]


def bol(kayitlar):
    """Etiket ve stile göre katmanlı böler, böylece val setinde her stil temsil edilir."""
    rnd = random.Random(TOHUM)
    gruplar = defaultdict(list)
    for r in kayitlar:
        gruplar[(r["etiket"], r["stil"])].append(r)
    train, val = [], []
    for anahtar in sorted(gruplar):
        g = gruplar[anahtar]
        rnd.shuffle(g)
        n_val = round(len(g) * VAL_ORANI)
        val += g[:n_val]
        train += g[n_val:]
    rnd.shuffle(train)
    rnd.shuffle(val)
    return train, val


def sizinti_kontrol(egitim, dosya, esik=0.6):
    """Test örneklerinin eğitim/val verisinde neredeyse aynısı varsa raporlar."""
    yol = DATA / dosya
    if not yol.exists():
        return [f"  ({dosya} yok)"]
    test = [json.loads(l) for l in yol.read_text(encoding="utf-8").splitlines() if l.strip()]
    gramlar = [trigramlar(r["mesaj"]) for r in egitim]
    satirlar = []
    for no, t in enumerate(test, 1):
        tg = trigramlar(t["mesaj"])
        skor, i = max((jaccard(tg, g), i) for i, g in enumerate(gramlar))
        en_yakin = egitim[i]
        if skor >= esik:
            satirlar.append(f"  [SIZINTI {skor:.2f}] test:{no} ~ {en_yakin['_yer']}: {t['mesaj'][:60]}")
    dagilim = Counter(t["etiket"] for t in test)
    satirlar.append(f"  {len(test)} test örneği: " + ", ".join(f"{e} {dagilim[e]}" for e in ETIKETLER))
    return satirlar


def yaz(yol, kayitlar):
    with yol.open("w", encoding="utf-8") as f:
        for r in kayitlar:
            f.write(json.dumps({k: v for k, v in r.items() if not k.startswith("_")}, ensure_ascii=False) + "\n")


def main():
    kayitlar, hatalar = oku()
    if hatalar:
        print("HATALAR:\n  " + "\n  ".join(hatalar))
        sys.exit(1)

    rapor = [f"Ham kayıt: {len(kayitlar)}", "", "Tekrar / benzerlik kontrolü:"]
    temiz = tekrar_ayikla(kayitlar, rapor)
    if len(rapor) == 3:
        rapor.append("  (yok)")
    train, val = bol(temiz)

    rapor += ["", f"Temiz kayıt: {len(temiz)}  ->  train {len(train)}, val {len(val)}", "",
              f"{'Etiket':12s} {'toplam':>6s} {'train':>6s} {'val':>5s}"]
    ct, cv = Counter(r["etiket"] for r in train), Counter(r["etiket"] for r in val)
    for e in ETIKETLER:
        rapor.append(f"{e:12s} {ct[e] + cv[e]:6d} {ct[e]:6d} {cv[e]:5d}")

    rapor += ["", "Stil dağılımı (toplam):"]
    for s, c in sorted(Counter(r["stil"] for r in temiz).items()):
        rapor.append(f"  {s:2d}: {c}")

    uzunluk = sorted(len((r["konu"] + " " + r["mesaj"]).split()) for r in temiz)
    rapor += ["", f"Kelime sayısı (konu+mesaj): min {uzunluk[0]}, medyan {uzunluk[len(uzunluk) // 2]}, "
                  f"ort {sum(uzunluk) / len(uzunluk):.0f}, maks {uzunluk[-1]}"]

    for dosya in ("test_zor.jsonl", "test_yeni.jsonl"):
        rapor += ["", f"Test seti ({dosya}) sızıntı kontrolü:"] + sizinti_kontrol(temiz, dosya)

    yaz(DATA / "train.jsonl", train)
    yaz(DATA / "val.jsonl", val)
    (DATA / "rapor.txt").write_text("\n".join(rapor) + "\n", encoding="utf-8")
    print("\n".join(rapor))


if __name__ == "__main__":
    main()
