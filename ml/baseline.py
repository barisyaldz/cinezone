"""TF-IDF + lojistik regresyon baseline'ı. BERT modelinin geçmesi gereken çıta.

Kullanım: python baseline.py
"""
import json
import sys
from pathlib import Path

from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score
from sklearn.pipeline import make_pipeline

VERI = Path(__file__).resolve().parent / "data" / "destek"


def oku(ad):
    yol = VERI / ad
    if not yol.exists():
        return []
    with open(yol, encoding="utf-8") as f:
        return [json.loads(satir) for satir in f if satir.strip()]


def metin(k):
    return k["konu"] + " . " + k["mesaj"]


def egit(train):
    model = make_pipeline(
        TfidfVectorizer(analyzer="char_wb", ngram_range=(2, 5), sublinear_tf=True),
        LogisticRegression(C=10, max_iter=2000),
    )
    model.fit([metin(k) for k in train], [k["etiket"] for k in train])
    return model


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    train = oku("train.jsonl")
    model = egit(train)
    print(f"train {len(train)}")
    for ad in ("val.jsonl", "test_zor.jsonl", "test_yeni.jsonl"):
        kayitlar = oku(ad)
        if not kayitlar:
            continue
        tahmin = model.predict([metin(k) for k in kayitlar])
        dogru = accuracy_score([k["etiket"] for k in kayitlar], tahmin)
        print(f"{ad}: %{dogru * 100:.1f} ({round(dogru * len(kayitlar))}/{len(kayitlar)})")


if __name__ == "__main__":
    main()
