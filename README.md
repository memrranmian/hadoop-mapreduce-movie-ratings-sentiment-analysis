# Assignment 05: Movie Ratings and Sentiment Analysis using Hadoop

**Course:** DS 584: Cloud Computing (Fall 2026)  
**Environment:** Windows 10 Enterprise (WSL2 Ubuntu) — `mim@DESKTOP-NE7TQR3`  
**Hadoop Version:** Apache Hadoop 3.3.6 (Pseudo-Distributed Mode on YARN)

---

## Project Structure

```text
ccproj5-1/
├── src/
│   ├── MovieAverageRating.java          # Milestone 2 MapReduce source
│   └── SentimentAnalysis.java           # Milestone 3 MapReduce source
├── deliverables/
│   ├── code.zip                         # Zipped Java source files for submission
│   ├── milestone1_console.txt           # Milestone 1 WordCount console log
│   ├── milestone1_wordcount_output.txt  # Milestone 1 WordCount output
│   ├── milestone2_console.txt           # Milestone 2 console log
│   ├── movie_avg_ratings.txt            # Milestone 2 output (59,047 movies)
│   ├── milestone3_console.txt           # Milestone 3 console log
│   ├── positive_tweets.json             # Milestone 3 positive tweets (125,437)
│   ├── negative_tweets.json             # Milestone 3 negative tweets (541,245)
│   ├── neutral_tweets.json              # Milestone 3 neutral tweets (297,118)
│   ├── Assignment_5_Report.md           # Ready-to-submit report with screenshots
│   └── screenshots/
│       ├── milestone1_wordcount.png
│       ├── milestone2_movie_ratings.png
│       └── milestone3_sentiment_analysis.png
├── README.md                            # Working & intuition (this file)
└── SETUP_GUIDE.md                       # Reproducible setup guide for any PC
```

---

## How It Works & Intuition

### Milestone 01: Hadoop Pseudo-Distributed Setup & WordCount
- **Intuition:** In *pseudo-distributed* mode, all Hadoop daemons (`NameNode`, `DataNode`, `SecondaryNameNode`, `ResourceManager`, `NodeManager`) run as separate Java processes on a single machine, simulating a real multi-node cluster over `localhost`.
- **Working:**
  1. Configured `core-site.xml` (`fs.defaultFS = hdfs://localhost:9000`), `hdfs-site.xml` (`dfs.replication = 1`), `mapred-site.xml` (`mapreduce.framework.name = yarn`), and `yarn-site.xml` (`mapreduce_shuffle`).
  2. Formatted HDFS (`hdfs namenode -format`) and started HDFS + YARN daemons.
  3. Uploaded Hadoop's XML config files to HDFS (`/user/mim/m1_input`) and ran the built-in `wordcount` example (`job_1796670786890_0001`), producing **614** unique word counts from **763** input lines.

### Milestone 02: Movie Rating Analysis (`MovieAverageRating.java`)
- **Dataset:** `ratings.txt` (~678 MB, **25,000,095** comma-separated records: `userId,movieId,rating,timestamp`).
- **Intuition:** Computing an average is not directly associative, so we cannot average partial averages. Instead, we pass `(sum, count)` pairs so a **Combiner** can pre-aggregate locally on each mapper node before shuffling across the network.
- **Working:**
  1. **Mapper (`RatingMapper`):** Parses each line, extracts `movieId` and `rating`, and emits `(movieId, "rating,1")`.
  2. **Combiner (`RatingCombiner`):** Sums local ratings and counts per `movieId`, emitting `(movieId, "localSum,localCount")`. This reduced shuffle records from **25,000,095** down to **314,367** (~98.7% reduction).
  3. **Reducer (`RatingReducer`):** Totals `(sum, count)` across all mappers for each `movieId`, computes `sum / count` rounded to 4 decimal places, and writes **59,047** movie averages to `movie_avg_ratings.txt`.

### Milestone 03: Twitter Sentiment Analysis (`SentimentAnalysis.java`)
- **Datasets:** `twitter.json` (**963,800** JSON tweets), `positive_words.txt` (2,006 words), `negative_words.txt` (4,783 words), `stop_words.txt` (505 words).
- **Intuition:** Loading the three word lists once per mapper via Hadoop's **Distributed Cache** avoids re-reading them from HDFS for every tweet. Using `MultipleOutputs` in the Reducer routes each tweet into its own category file (`positive`, `negative`, `neutral`) in a single MapReduce pass.
- **Working:**
  1. **Setup:** Each mapper loads `positive_words.txt`, `negative_words.txt`, and `stop_words.txt` from the Distributed Cache into `HashSet<String>` for $O(1)$ lookups.
  2. **Mapper (`SentimentMapper`):** Parses each JSON tweet using Jackson `ObjectMapper`, extracts `social_feed`, lowercases and strips edge punctuation, skips stop words, and counts positive ($p_i$) and negative ($n_i$) words.
  3. **Scoring:** Computes $s_i = \frac{p_i - n_i}{p_i + n_i + 1}$:
     - $s_i > 0 \rightarrow$ `"positive"` (**125,437** tweets)
     - $s_i < 0 \rightarrow$ `"negative"` (**541,245** tweets)
     - $s_i = 0 \rightarrow$ `"neutral"` (**297,118** tweets)
  4. **Reducer (`SentimentReducer`):** Appends `"sentiment"` to the original JSON document and writes to `positive-r-00000`, `negative-r-00000`, and `neutral-r-00000` via `MultipleOutputs`. Total verified output: **963,800** tweets (100% preserved).
