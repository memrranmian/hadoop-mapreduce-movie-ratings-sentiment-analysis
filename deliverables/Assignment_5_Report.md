# DS 584: Cloud Computing — Assignment 05 Report
**Title:** Movie Ratings and Sentiment Analysis using Hadoop  
**Student / System:** `mim@DESKTOP-NE7TQR3` (Windows 10 Enterprise / WSL2 Ubuntu)  
**Instructor:** Dr. Muhammad Abdullah  

---

## Milestone 01: Install Hadoop using Pseudo-Distributed Operation

Apache Hadoop **3.3.6** was installed and configured in pseudo-distributed mode on WSL2 Ubuntu (`mim@DESKTOP-NE7TQR3`) with OpenJDK 11 (`11.0.33.1`).  
- `core-site.xml`: `fs.defaultFS = hdfs://localhost:9000`
- `hdfs-site.xml`: `dfs.replication = 1`
- `mapred-site.xml`: `mapreduce.framework.name = yarn`
- `yarn-site.xml`: `yarn.nodemanager.aux-services = mapreduce_shuffle`

All 5 Hadoop daemons (`NameNode`, `DataNode`, `SecondaryNameNode`, `ResourceManager`, `NodeManager`) were verified running via `jps`, and the built-in `wordcount` example (`job_1796670786890_0001`) completed successfully on HDFS (`/user/mim/m1_input` -> `/user/mim/m1_output`), processing **763** input records and outputting **614** unique word counts.

![Milestone 1 Console Output](screenshots/milestone1_wordcount.png)

---

## Milestone 02: Movie Rating Analysis Using Hadoop

**Source Code:** `src/MovieAverageRating.java` (packaged in `code.zip`)  
**Output File:** `deliverables/movie_avg_ratings.txt`

### Approach
- **Mapper (`RatingMapper`):** Reads each line (`userId,movieId,rating,timestamp`) and emits `(movieId, "rating,1")`.
- **Combiner (`RatingCombiner`):** Pre-aggregates `(sum, count)` locally per mapper, reducing intermediate records from **25,000,095** to **314,367**.
- **Reducer (`RatingReducer`):** Sums `(sum, count)` across all splits for each `movieId` and outputs the average rating rounded to 4 decimal places.

### Results & Validation
- **YARN Job:** `job_1796670786890_0002` — Completed successfully (`Failed Shuffles = 0`).
- **Input Records:** `25,000,095` ratings (`678,277,338` bytes).
- **Output Records:** `59,047` unique movies.
- **Independent Cross-Check:** Verified sample movies against raw `ratings.txt` (e.g., Movie `1`: `3.8937`, Movie `296`: `4.1889`, Movie `58559`: `4.1665`).

![Milestone 2 Console Output](screenshots/milestone2_movie_ratings.png)

---

## Milestone 03: Sentiment Analysis Using Hadoop

**Source Code:** `src/SentimentAnalysis.java` (packaged in `code.zip`)  
**Output Files:**
- `deliverables/positive_tweets.json` (**125,437** tweets)
- `deliverables/negative_tweets.json` (**541,245** tweets)
- `deliverables/neutral_tweets.json` (**297,118** tweets)

### Approach
- **Distributed Cache:** `positive_words.txt` (2,006 words), `negative_words.txt` (4,783 words), and `stop_words.txt` (505 words) are distributed to mappers via `job.addCacheFile(...)`.
- **Mapper (`SentimentMapper`):** Parses each JSON line with Jackson `ObjectMapper`, extracts `social_feed`, removes stop words, counts positive ($p_i$) and negative ($n_i$) words, and computes:
  $$s_i = \frac{p_i - n_i}{p_i + n_i + 1}$$
  Appends `"sentiment": "positive" | "negative" | "neutral"` to the original JSON object.
- **Reducer (`SentimentReducer`):** Uses Hadoop `MultipleOutputs` to write each category to its own JSON output file (`positive-r-00000`, `negative-r-00000`, `neutral-r-00000`).

### Results & Validation
- **YARN Job:** `job_1796670786890_0003` — Completed successfully (`Failed Shuffles = 0`).
- **Total Input / Output:** `125,437 + 541,245 + 297,118 = 963,800` tweets (100% of `twitter.json` accounted for; every line validated as well-formed JSON with the `"sentiment"` attribute).

![Milestone 3 Console Output](screenshots/milestone3_sentiment_analysis.png)
