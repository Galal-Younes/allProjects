# Artificial Intelligence - Text Classification with 20 Newsgroups

A text classification project: given one forum post, decide which of 20 newsgroup topics it belongs to.
The data is the 20 Newsgroups collection, about 18,800 posts from 1993 Usenet groups covering religion,
politics, computers, sport, cars, science and medicine. The text is real and messy - e-mail headers,
quoted replies, addresses, links - so most of the work is cleaning it before any model sees it.

- `01_project_and_data.ipynb` - the idea, why this dataset, and the first look at the data: the two
 splits as fetched, class counts, document lengths, and sample posts printed raw.
- `02_cleaning_and_preparation.ipynb` - the cleaning pipeline (lowercase, headers, quoted replies,
 addresses, links, numbers, punctuation, whitespace), the minimum-length rule, the train/validation/test
 split, and the cleaned file.
- `03_models_and_evaluation.ipynb` - TF-IDF, three models compared on the validation set, the best one
 evaluated on the test set with accuracy, a confusion matrix and per-class precision and recall, and the
 conclusions.
- `data/raw/20newsgroups_raw.csv` - the 18,846 documents exactly as `fetch_20newsgroups` returned them,
 before any cleaning.
- `data/processed/20newsgroups_cleaned.csv` - the 17,977 documents that survived cleaning, with their
 split (`train`, `validation`, `test`).
- `figures/` - the charts the notebooks draw: class distribution, document lengths, the model comparison
 and the confusion matrix. `figures/model_comparison.csv` and `figures/per_class_metrics.csv` hold the
 same numbers as tables.
- `report.pdf` - the short report (Arabic) with the results and the confusion matrix.

## Results

Trained on 9,186 documents, compared on a 1,620-document validation set, and the winner evaluated once on
the 7,171-document test set.

| Model | Validation accuracy | Validation macro F1 | Train time |
| --- | --- | --- | --- |
| Multinomial NB (`alpha=0.01`) | 0.8549 | 0.8510 | 0.02s |
| Logistic Regression (`C=10`) | 0.8549 | 0.8487 | 11.50s |
| Linear SVM (`C=0.5`) | **0.8623** | **0.8552** | 0.37s |

Best model, Linear SVM, on the test set: **accuracy 0.7707, macro F1 0.7595** (5,527 of 7,171 documents
correct).

The three models are within one point of each other, which says the TF-IDF representation carries most of
the result. The confusion is concentrated in the topics that share vocabulary: `talk.politics.misc` is
read as `talk.politics.guns` (27.9% of that class), and `talk.religion.misc` as `soc.religion.christian`
(23.0%). The strong classes are the ones with their own vocabulary, such as `rec.sport.hockey` (F1 0.925).

The validation numbers are higher than the test numbers on purpose: the validation set is drawn from the
same pool as the training data, so it is optimistic. The test split is the official one that ships with
the dataset, and it is the number to quote.

## How to run

The three notebooks run in order, and each one reads what the previous one saved. Total run time is about
25 seconds on a CPU; no GPU and no TensorFlow, only `scikit-learn`, `pandas` and `matplotlib`.

On Google Colab:

1. Upload the whole `ai` folder to Colab (or open it from Google Drive).
2. Open `01_project_and_data.ipynb` and run all cells. It downloads the dataset once (about 20 MB) and
   writes `data/raw/20newsgroups_raw.csv`.
3. Open `02_cleaning_and_preparation.ipynb` and run all cells. It writes
   `data/processed/20newsgroups_cleaned.csv`.
4. Open `03_models_and_evaluation.ipynb` and run all cells. It prints the comparison table, the
   classification report and the confusion matrix.

Locally:

```bash
pip install scikit-learn pandas matplotlib
jupyter lab
```

Then run the three notebooks in the same order from the folder that contains them, so the relative paths
(`data/raw/...`, `figures/...`) resolve.

## Cleaning decisions

| Step | Removes | Why |
| --- | --- | --- |
| Lowercase | case differences | `The` and `the` are the same word |
| Headers | `From:`, `Subject:`, `Article-I.D.:` ... | they name the sender and the server, not the topic |
| Quoted replies | lines starting with `>` and `... writes:` | repeated text from other posts mixes the classes |
| Addresses and links | `x@y.com`, `http://...` | not words, and they point at a place, not a topic |
| Numbers | `1993`, `24` | rare, no meaning on their own, and they inflate the vocabulary |
| Punctuation | `.,!?()` | `word.` and `word` must be the same feature |
| Whitespace | extra spaces and blank lines | keeps the stored text compact |

Documents with fewer than 20 words after cleaning are dropped: 869 of them (4.6%), which leaves 17,977.
They carry no topic signal, and keeping them only adds noise to the confusion matrix.

## Limitations

- The model only knows words it has seen. A topic described with new vocabulary is classified by whatever
  words it shares with the training set.
- `talk.religion.misc`, `talk.politics.misc` and `alt.atheism` are weak (F1 0.472, 0.614 and 0.612)
  because they are general topics that share their words with their neighbours.
- The validation set comes from the training pool, so the honest number is the test one (0.7707).
