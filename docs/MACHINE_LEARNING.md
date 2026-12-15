# Machine learning

[Back to README](../README.md)

## Goal

Support tickets should reach the administrators who can solve them. The model reads a ticket's subject and first message, both in Turkish, and predicts one of the categories used by the API:

| Category | Covers |
|---|---|
| `PAYMENT` | Subscriptions, charges, refunds, invoices |
| `ACCOUNT` | Sign-in, password, email verification, stolen account |
| `BAN_APPEAL` | Questions about a sanction on the user's **own** account |
| `CONTENT` | A problem with, or request for, a particular film |
| `TECHNICAL` | General faults in the site or player |
| `COMMUNITY` | Other users' behaviour |
| `SUGGESTION` | Feature ideas and general feedback |
| `OTHER` | Greetings, unrelated or meaningless text |

**Status:** trained and evaluated, not yet called by the API.

## Data

The data set contains 1,679 cleaned examples: 1,430 for training and 249 for validation. All of it is **synthetic** text written for a film platform, with 206 to 218 examples per category.

The examples cover ten writing styles, including very short, angry, formal, misspelled, and Turkish typed without Turkish characters. The style scheme was adapted from [moganai/lavoir-dialogues-tr](https://huggingface.co/datasets/moganai/lavoir-dialogues-tr) (CC BY 4.0).

A [labelling guide](../ml/data/destek/ETIKET_REHBERI.md) (in Turkish) settles ambiguous cases. Two examples:

- If the sanction is on the user's own account, it is `BAN_APPEAL`; if they are complaining about someone else, it is `COMMUNITY`.
- If one film is affected, it is `CONTENT`; if every film is affected, it is `TECHNICAL`.

`veri_hazirla.py` validates the raw files, removes exact and near duplicates using character trigram similarity, makes a split balanced by category and style, and checks that test examples do not closely match training examples.

Two separate 80-example test sets are never used for training:

- `test_zor.jsonl`: difficult boundary cases. Its errors were inspected during development, so its score is optimistic.
- `test_yeni.jsonl`: a newer set that was not used for model selection or error analysis.

## Models

**Baseline.** TF-IDF over character n-grams (2 to 5) with logistic regression. Character n-grams suit Turkish suffixes and spelling mistakes.

**BERTurk.** `dbmdz/bert-base-turkish-cased`, fine-tuned with an eight-class output layer:

| Setting | Value |
|---|---|
| Input | Subject and message as a sentence pair, up to 128 tokens |
| Batch size | 16 |
| Optimizer | AdamW, weight decay 0.01, linear warm-up over 10% of steps |
| Maximum epochs | 8, stopping after 3 without improvement |
| Selection | Validation macro F1, then validation loss |
| Calibration | Temperature scaling on the validation set |

The script defines three training configurations. The published result is from the basic one (learning rate 2e-5, epoch 4). The third configuration was stopped early, so the search was not exhaustive.

## Results

| Set | BERTurk | Baseline | Only BERTurk correct | Only baseline correct |
|---|---:|---:|---:|---:|
| Validation (249) | 97.2% | 93.2% | 12 | 2 |
| `test_zor` (80) | 96.2% | 96.2% | 2 | 2 |
| `test_yeni` (80) | 92.5% | 90.0% | 4 | 2 |

On `test_yeni`:

- Macro F1 is 0.923.
- The weakest category is `BAN_APPEAL`, with F1 0.778 and recall 0.70.
- With a 60% confidence threshold, the model answers 78 of 80 tickets with 94.9% accuracy. Four of its six mistakes are above the threshold, so confidence alone is not a reliable safeguard.

### How to read these results

The training and test texts are synthetic and share an origin, so real tickets will probably be harder. The test sets are also small: a difference of two examples is not conclusive. Collecting real, anonymized tickets is the most valuable next step.

## Running it

Run these from `ml/`. Installing the dependencies in a virtual environment is recommended.

```bash
pip install -r requirements.txt
python indir_model.py      # download the BERTurk base model
python veri_hazirla.py     # validate, clean and split the data
python baseline.py         # train and score the baseline
python egit.py             # fine-tune BERTurk
python degerlendir.py      # compare both models
python dene.py             # try the model interactively
```

Model weights are not stored in Git.

## What comes next

1. **Ticket routing.** Serve the chosen model from a small Python service and have the API request a category when a ticket is opened. Low-confidence predictions should fall back to the user's choice.
2. **Mood-based recommendation.** Detect mood and preferred genre from the user's prompt and turn them into catalog filters. The model has been prepared separately and is not in this repository yet.
3. **Spoiler detection.** Flag comments that reveal the plot. The API already stores a spoiler mark and the interface blurs marked comments; today an admin sets the mark by hand.

The API already uses a replaceable design for a similar task: comment quality is decided through the `CommentQualityClassifier` interface. It is currently rule-based, and each decision records its source so that old comments can be re-evaluated after a model is introduced.
