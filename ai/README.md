# Artificial Intelligence - Sentiment Classification of IMDb Reviews

A text classification project: given one IMDb movie review, decide whether the writer liked the film or
not. Two classes only, `positive` and `negative`, so the problem is binary classification.

The data is the Stanford Large Movie Review Dataset (aclImdb v1): 50,000 labelled reviews, 25,000 for
training and 25,000 for testing, balanced at 25,000 positive and 25,000 negative. The labels are not
opinions, they are the star ratings: a review scored 4 out of 10 or less is negative, 7 or more is
positive, and the neutral ones were left out. No movie has more than 30 reviews and the two splits share
no movies, so the model cannot win by memorising a title. The text is raw - HTML `<br />` tags, mixed
case, numbers and punctuation - so cleaning is a real part of the work.

- `01_project_and_data.ipynb` - the idea, why this dataset, and the first look at the raw data: the four
  source folders, class counts, review lengths, and sample reviews printed as they are.
- `02_cleaning_and_preparation.ipynb` - the cleaning pipeline step by step (HTML tags, lowercase,
  numbers, punctuation, whitespace), the minimum-length rule, the train/validation/test split, and the
  cleaned file.
- `03_models_and_evaluation.ipynb` - TF-IDF, three models compared on the validation set, the best one
  evaluated once on the test set with accuracy, a confusion matrix and per-class precision and recall,
  and the conclusions.
- `data/raw/reviews_raw.csv` - the 50,000 reviews exactly as read from the source files, with their
  label and split, before any cleaning.
- `data/processed/reviews_cleaned.csv` - the 49,973 reviews that survived cleaning, with their split
  (`train`, `validation`, `test`).
- `figures/` - the charts the notebooks draw: class balance, review lengths, the model comparison and
  the confusion matrix. `figures/model_comparison.csv` and `figures/per_class_metrics.csv` hold the same
  numbers as tables.
- `report.pdf` - the short report (Arabic) with the results and the confusion matrix.

## Results

Trained on 19,989 reviews, compared on a 4,997-review validation set, and the winner evaluated once on
the 24,987-review test set.

| Model | Validation accuracy | Validation macro F1 | Train time |
| --- | --- | --- | --- |
| Linear SVM (`C=0.5`) | **0.9035** | **0.9035** | 0.56s |
| Logistic Regression (`C=10`) | 0.9027 | 0.9027 | 1.39s |
| Multinomial NB (`alpha=0.1`) | 0.8839 | 0.8839 | 0.04s |

Best model, Linear SVM, on the test set: **accuracy 0.9029, macro F1 0.9029** (22,562 of 24,987 reviews
correct).

| Class | Precision | Recall | F1 | Support |
| --- | --- | --- | --- | --- |
| negative | 0.9046 | 0.9009 | 0.9028 | 12,494 |
| positive | 0.9013 | 0.9050 | 0.9031 | 12,493 |

The two linear models are within 0.1 points of each other, which says the TF-IDF representation carries
most of the result. Naive Bayes is two points behind because it assumes the words are independent, and
that stops being true once bigrams are in the features. The confusion is symmetric: 1,238 negative
reviews were read as positive (9.9%) and 1,187 positive as negative (9.5%), and the examples printed in
notebook 03 are mostly reviews that praise and criticise in the same paragraph.

The validation numbers are honest: the validation set is drawn from the training pool and is never
trained on, and the test split is the official one that ships with the dataset. The test set was touched
once, after the model was fixed.

## How to run

The three notebooks run in order, and each one reads what the previous one saved. Total run time is
about 30 seconds on a CPU, plus the one-time 84 MB download in the first notebook; no GPU, no
TensorFlow, only `scikit-learn`, `pandas` and `matplotlib`.

On Google Colab:

1. Upload the whole `ai` folder to Colab (or open it from Google Drive).
2. Open `01_project_and_data.ipynb` and run all cells. It downloads the dataset once (about 84 MB) and
   writes `data/raw/reviews_raw.csv`.
3. Open `02_cleaning_and_preparation.ipynb` and run all cells. It writes
   `data/processed/reviews_cleaned.csv`.
4. Open `03_models_and_evaluation.ipynb` and run all cells. It prints the comparison table, the
   classification report and the confusion matrix.

Locally:

```bash
pip install scikit-learn pandas matplotlib
jupyter lab
```

Then run the three notebooks in the same order from the folder that contains them, so the relative paths
(`data/raw/...`, `figures/...`) resolve. The downloaded dataset folder (`data/raw/aclImdb/`) and its
archive are not committed; notebook 01 fetches them again if they are missing.

## Cleaning decisions

| Step | Removes | Why |
| --- | --- | --- |
| HTML tags | `<br />`, `<i>` ... | markup from the IMDb page, not words the writer wrote |
| Lowercase | case differences | `The` and `the` are the same word |
| Numbers | `1994`, `10`, `8` | rare, no meaning on their own, and they inflate the vocabulary |
| Punctuation | `.,!?()"` | `great.` and `great` must be the same feature |
| Whitespace | extra spaces and blank lines | keeps the stored text compact |

Reviews with fewer than 20 words after cleaning are dropped: 27 of them (0.05%), which leaves 49,973.
The dataset is already curated (only reviews with a clear 1-4 or 7-10 rating are in it), so this rule
removes almost nothing.

The vocabulary falls from 438,729 distinct tokens in the raw text to 99,420 after cleaning, 77.3%
smaller, because the different spellings of one word collapse into one.

## Limitations

- The model only knows words it has seen. A review written in new slang, or one whose genre vocabulary
  never appeared in training, is classified by whatever words it shares with the training set.
- Sarcasm and mixed reviews are the weak spot: `great acting, terrible plot` is decided by whichever
  words weigh more in the TF-IDF vector.
- 99 test reviews (0.40%) are exact duplicates of a training review after cleaning. The official split
  was kept as it is; the effect is smaller than half a point.
- Tuning was done on the validation set only, and the test set was evaluated once, after the model was
  fixed.
