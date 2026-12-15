"""Eğitilen BERT modelini TF-IDF baseline'ıyla aynı veride karşılaştırır.

test_yeni seçimde ve hata incelemesinde kullanılmamış tek settir; asıl ölçüt odur.
test_zor'un hataları daha önce görüldüğü için skoru artık iyimser sayılmalı.

Kullanım: python degerlendir.py [--model KLASOR] [--esik 0.6]
Rapor   : <model klasörü>/degerlendirme.txt
"""
import argparse
import json
import sys
from pathlib import Path

import numpy as np
import torch
from sklearn.metrics import accuracy_score, classification_report
from transformers import AutoTokenizer, BertForSequenceClassification

from baseline import egit as tfidf_egit, metin, oku

ML = Path(__file__).resolve().parent
VARSAYILAN_MODEL = ML / "models" / "destek-siniflandirici-v2"
SETLER = ["val.jsonl", "test_zor.jsonl", "test_yeni.jsonl"]


@torch.no_grad()
def olasiliklar(model, tokenizer, kayitlar, sicaklik):
    model.eval()
    sonuc = []
    for i in range(0, len(kayitlar), 16):
        parti = kayitlar[i:i + 16]
        girdi = tokenizer([k["konu"] for k in parti], [k["mesaj"] for k in parti],
                          truncation=True, max_length=128, padding=True, return_tensors="pt")
        sonuc.append(torch.softmax(model(**girdi).logits / sicaklik, dim=-1).numpy())
    return np.concatenate(sonuc)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--model", type=Path, default=VARSAYILAN_MODEL)
    ap.add_argument("--esik", type=float, default=0.6)
    args = ap.parse_args()
    sys.stdout.reconfigure(encoding="utf-8")

    sicaklik = json.loads((args.model / "kalibrasyon.json").read_text(encoding="utf-8"))["sicaklik"]
    tokenizer = AutoTokenizer.from_pretrained(args.model, local_files_only=True)
    model = BertForSequenceClassification.from_pretrained(args.model, local_files_only=True)
    etiketler = [model.config.id2label[i] for i in range(model.config.num_labels)]
    tfidf = tfidf_egit(oku("train.jsonl"))

    rapor = [f"Model: {args.model.name}, sıcaklık {sicaklik:.2f}, güven eşiği %{args.esik * 100:.0f}"]
    for ad in SETLER:
        kayitlar = oku(ad)
        gercek = np.array([etiketler.index(k["etiket"]) for k in kayitlar])
        p = olasiliklar(model, tokenizer, kayitlar, sicaklik)
        tahmin, guven = p.argmax(axis=1), p.max(axis=1)
        tfidf_tahmin = np.array([etiketler.index(e) for e in tfidf.predict([metin(k) for k in kayitlar])])

        bert_dogru, tfidf_dogru = tahmin == gercek, tfidf_tahmin == gercek
        rapor += ["", f"===== {ad} ({len(kayitlar)} örnek) =====",
                  f"BERT   doğruluk %{bert_dogru.mean() * 100:.1f} ({bert_dogru.sum()}/{len(kayitlar)})",
                  f"TF-IDF doğruluk %{tfidf_dogru.mean() * 100:.1f} ({tfidf_dogru.sum()}/{len(kayitlar)})",
                  f"Yalnız BERT doğru: {(bert_dogru & ~tfidf_dogru).sum()}, "
                  f"yalnız TF-IDF doğru: {(~bert_dogru & tfidf_dogru).sum()}"]
        secili = guven >= args.esik
        if secili.any():
            rapor.append(f"Güven >= eşik: {secili.sum()}/{len(kayitlar)} örneğe öneri, doğruluk "
                         f"%{accuracy_score(gercek[secili], tahmin[secili]) * 100:.1f}; "
                         f"{(~bert_dogru).sum()} hatanın {(~bert_dogru & secili).sum()} tanesi eşiği geçiyor")
        if ad == "val.jsonl":
            continue
        rapor.append(classification_report(gercek, tahmin, labels=list(range(len(etiketler))),
                                           target_names=etiketler, digits=3, zero_division=0))
        rapor.append("BERT yanlışları:")
        for k, t, g, ti in zip(kayitlar, tahmin, guven, tfidf_tahmin):
            if etiketler[t] != k["etiket"]:
                rapor.append(f"  [{k['etiket']} -> {etiketler[t]}, güven %{g * 100:.0f}, "
                             f"TF-IDF: {etiketler[ti]}] {k['konu']} | {k['mesaj']}")

    metin_rapor = "\n".join(rapor)
    print(metin_rapor)
    (args.model / "degerlendirme.txt").write_text(metin_rapor + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
