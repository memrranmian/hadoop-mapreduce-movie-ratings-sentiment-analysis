# Beginner's Step-by-Step Guide: Build & Run Hadoop Assignment 05 from Scratch

This guide is written for **anyone—even with zero prior experience in Hadoop or Linux**. Follow each small step in order, copy-paste the commands, and you will have the entire assignment running on your own Windows 10/11 PC with 100% accuracy.

---

## What You Are Building (In Plain English)
You will set up **Apache Hadoop** (a tool that processes huge files by splitting work into small pieces) inside **Ubuntu Linux on Windows (WSL2)**, and run three tasks:
1. **Milestone 1 (WordCount):** Test that Hadoop works by counting words in a few small config files.
2. **Milestone 2 (Movie Ratings):** Calculate the average rating for **59,047 movies** from **25 million** user ratings (`ratings.txt`).
3. **Milestone 3 (Twitter Sentiment):** Read **963,800 tweets** (`twitter.json`), score each tweet as `positive`, `negative`, or `neutral`, and save them into 3 separate JSON files.

---

## Part 1: Install Ubuntu (WSL2) on Windows

1. Click the **Windows Start** button, type **`PowerShell`**, right-click **Windows PowerShell**, and choose **Run as administrator**.
2. Type this command and press **Enter**:
   ```powershell
   wsl --install -d Ubuntu
   ```
3. **Restart your computer** when prompted.
4. After restarting, an **Ubuntu** window will open automatically.
   - It will ask you to **create a username** (example: `mim`) and a **password** (type it—nothing will show on screen as you type, that is normal—then press **Enter**).
   - Remember this username and password!

---

## Part 2: Install Dependencies (Java & SSH)

Inside your **Ubuntu** terminal window, copy and paste each block one by one:

1. **Update Ubuntu and install Java 11, SSH, and `wget`:**
   ```bash
   sudo apt update && sudo apt install -y openjdk-11-jdk openssh-server wget
   ```
   *(Enter your Ubuntu password if asked.)*

2. **Start the SSH service and allow passwordless login to your own PC (`localhost`):**
   *(Hadoop uses SSH behind the scenes to start its background services.)*
   ```bash
   sudo service ssh start
   ssh-keygen -t rsa -P "" -f ~/.ssh/id_rsa
   cat ~/.ssh/id_rsa.pub >> ~/.ssh/authorized_keys
   chmod 600 ~/.ssh/authorized_keys
   ```
   Test that it works:
   ```bash
   ssh -o StrictHostKeyChecking=no localhost echo "SSH_OK"
   ```
   You should see `SSH_OK`.

---

## Part 3: Download & Install Apache Hadoop 3.3.6

1. **Download Hadoop 3.3.6 (~700 MB):**
   ```bash
   wget https://dlcdn.apache.org/hadoop/common/hadoop-3.3.6/hadoop-3.3.6.tar.gz -O /tmp/hadoop-3.3.6.tar.gz
   ```

2. **Create folders and unpack Hadoop:**
   ```bash
   mkdir -p ~/hadoop ~/hadoop_data/namenode ~/hadoop_data/datanode
   tar -xzf /tmp/hadoop-3.3.6.tar.gz -C ~/hadoop --strip-components=1
   rm -f /tmp/hadoop-3.3.6.tar.gz
   ```

3. **Tell Ubuntu where Java and Hadoop live:**
   ```bash
   cat << 'EOF' >> ~/.bashrc
   export JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64
   export HADOOP_HOME=$HOME/hadoop
   export HADOOP_CONF_DIR=$HADOOP_HOME/etc/hadoop
   export HADOOP_MAPRED_HOME=$HADOOP_HOME
   export HADOOP_COMMON_HOME=$HADOOP_HOME
   export HADOOP_HDFS_HOME=$HADOOP_HOME
   export YARN_HOME=$HADOOP_HOME
   export PATH=$PATH:$HADOOP_HOME/bin:$HADOOP_HOME/sbin
   EOF
   source ~/.bashrc
   echo "export JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64" >> ~/hadoop/etc/hadoop/hadoop-env.sh
   ```

4. **Check that Hadoop is installed:**
   ```bash
   hadoop version
   ```
   You should see `Hadoop 3.3.6`.

---

## Part 4: Configure Hadoop (4 Small Files)

Copy and paste these 4 commands to configure Hadoop's storage (HDFS) and job runner (YARN):

1. **`core-site.xml`** (sets the main storage address):
   ```bash
   cat << 'EOF' > ~/hadoop/etc/hadoop/core-site.xml
   <configuration>
       <property>
           <name>fs.defaultFS</name>
           <value>hdfs://localhost:9000</value>
       </property>
   </configuration>
   EOF
   ```

2. **`hdfs-site.xml`** (sets replication to 1 copy and where data is stored):
   ```bash
   cat << EOF > ~/hadoop/etc/hadoop/hdfs-site.xml
   <configuration>
       <property>
           <name>dfs.replication</name>
           <value>1</value>
       </property>
       <property>
           <name>dfs.namenode.name.dir</name>
           <value>file://$HOME/hadoop_data/namenode</value>
       </property>
       <property>
           <name>dfs.datanode.data.dir</name>
           <value>file://$HOME/hadoop_data/datanode</value>
       </property>
   </configuration>
   EOF
   ```

3. **`mapred-site.xml`** (tells MapReduce to use YARN):
   ```bash
   cat << EOF > ~/hadoop/etc/hadoop/mapred-site.xml
   <configuration>
       <property>
           <name>mapreduce.framework.name</name>
           <value>yarn</value>
       </property>
       <property>
           <name>mapreduce.application.classpath</name>
           <value>\$HADOOP_MAPRED_HOME/share/hadoop/mapreduce/*:\$HADOOP_MAPRED_HOME/share/hadoop/mapreduce/lib/*</value>
       </property>
       <property>
           <name>yarn.app.mapreduce.am.env</name>
           <value>HADOOP_MAPRED_HOME=$HOME/hadoop</value>
       </property>
       <property>
           <name>mapreduce.map.env</name>
           <value>HADOOP_MAPRED_HOME=$HOME/hadoop</value>
       </property>
       <property>
           <name>mapreduce.reduce.env</name>
           <value>HADOOP_MAPRED_HOME=$HOME/hadoop</value>
       </property>
   </configuration>
   EOF
   ```

4. **`yarn-site.xml`** (enables data shuffling between Map and Reduce):
   ```bash
   cat << 'EOF' > ~/hadoop/etc/hadoop/yarn-site.xml
   <configuration>
       <property>
           <name>yarn.nodemanager.aux-services</name>
           <value>mapreduce_shuffle</value>
       </property>
       <property>
           <name>yarn.nodemanager.env-whitelist</name>
           <value>JAVA_HOME,HADOOP_COMMON_HOME,HADOOP_HDFS_HOME,HADOOP_CONF_DIR,CLASSPATH_PREPEND_DISTCACHE,HADOOP_YARN_HOME,HADOOP_HOME,PATH,LANG,TZ,HADOOP_MAPRED_HOME</value>
       </property>
   </configuration>
   EOF
   ```

---

## Part 5: Start Hadoop

1. **Format HDFS (only do this once!):**
   ```bash
   hdfs namenode -format
   ```

2. **Start HDFS and YARN:**
   ```bash
   start-dfs.sh
   start-yarn.sh
   ```

3. **Verify all 5 services are running:**
   ```bash
   jps
   ```
   You should see: `NameNode`, `DataNode`, `SecondaryNameNode`, `ResourceManager`, and `NodeManager`.

---

## Part 6: Run the 3 Milestones

> **Note:** Replace `/path/to/ccproj5-1` below with the actual path to your project folder in WSL (for example, `/mnt/d/sem-3-studies/Cloud Computing 26/finals/assgn/ccassgn5/ccproj5-1`).

### Milestone 1: WordCount Test
```bash
hdfs dfs -mkdir -p /user/$USER/m1_input
hdfs dfs -put ~/hadoop/etc/hadoop/*.xml /user/$USER/m1_input/
hadoop jar ~/hadoop/share/hadoop/mapreduce/hadoop-mapreduce-examples-3.3.6.jar wordcount /user/$USER/m1_input /user/$USER/m1_output
hdfs dfs -cat /user/$USER/m1_output/part-r-00000 | head -n 20
```
**Expected result:** Job finishes with `completed successfully` and prints word counts (614 unique words).

---

### Milestone 2: Movie Average Rating
1. **Compile the Java code:**
   ```bash
   mkdir -p ~/m2_run && cd ~/m2_run
   cp "/path/to/ccproj5-1/src/MovieAverageRating.java" .
   javac -classpath "$(hadoop classpath)" -d . MovieAverageRating.java
   jar cf MovieAverageRating.jar *.class
   ```

2. **Upload `ratings.txt` to HDFS and run the job:**
   ```bash
   hdfs dfs -mkdir -p /user/$USER/m2_input
   hdfs dfs -put "/path/to/ccproj5-1/Milestone 2 data- Movie Rating/ratings.txt" /user/$USER/m2_input/
   hadoop jar MovieAverageRating.jar MovieAverageRating /user/$USER/m2_input /user/$USER/m2_output
   ```

3. **Save and view the output:**
   ```bash
   hdfs dfs -get /user/$USER/m2_output/part-r-00000 ~/movie_avg_ratings.txt
   head -n 20 ~/movie_avg_ratings.txt
   wc -l ~/movie_avg_ratings.txt
   ```
   **Expected result:** `59047` lines (one average rating per movie).

---

### Milestone 3: Twitter Sentiment Analysis
1. **Compile the Java code:**
   ```bash
   mkdir -p ~/m3_run && cd ~/m3_run
   cp "/path/to/ccproj5-1/src/SentimentAnalysis.java" .
   javac -classpath "$(hadoop classpath)" -d . SentimentAnalysis.java
   jar cf SentimentAnalysis.jar *.class
   ```

2. **Unzip `twitter.json.tar.gz` and upload all files to HDFS:**
   ```bash
   tar -xzf "/path/to/ccproj5-1/Milestone 3 data-Sentiment analysis/twitter.json.tar.gz" -C .
   hdfs dfs -mkdir -p /user/$USER/m3_input /user/$USER/m3_lexicon
   hdfs dfs -put twitter.json /user/$USER/m3_input/
   hdfs dfs -put "/path/to/ccproj5-1/Milestone 3 data-Sentiment analysis/"*.txt /user/$USER/m3_lexicon/
   ```

3. **Run the Sentiment Analysis job:**
   ```bash
   hadoop jar SentimentAnalysis.jar SentimentAnalysis \
     /user/$USER/m3_input/twitter.json \
     /user/$USER/m3_output \
     /user/$USER/m3_lexicon/positive_words.txt \
     /user/$USER/m3_lexicon/negative_words.txt \
     /user/$USER/m3_lexicon/stop_words.txt
   ```

4. **Download the 3 JSON output files and check counts:**
   ```bash
   hdfs dfs -get /user/$USER/m3_output/positive-r-00000 ~/positive_tweets.json
   hdfs dfs -get /user/$USER/m3_output/negative-r-00000 ~/negative_tweets.json
   hdfs dfs -get /user/$USER/m3_output/neutral-r-00000 ~/neutral_tweets.json
   wc -l ~/positive_tweets.json ~/negative_tweets.json ~/neutral_tweets.json
   ```
   **Expected result:**
   - `positive_tweets.json`: **125,437** lines
   - `negative_tweets.json`: **541,245** lines
   - `neutral_tweets.json`: **297,118** lines
   - **Total:** **963,800** tweets

---

## Troubleshooting Quick Tips
- **If you restart your PC:** Open Ubuntu and run `sudo service ssh start && start-dfs.sh && start-yarn.sh` before running Hadoop jobs.
- **If `ResourceManager` doesn't stay running in WSL:** Start it with `ssh localhost "$HADOOP_HOME/bin/yarn --daemon start resourcemanager"`.
- **If an output folder already exists in HDFS:** Delete it first with `hdfs dfs -rm -r /user/$USER/m2_output` (or `m3_output`).
