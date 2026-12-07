# Reproducible Setup Guide (Any Windows WSL2 or Ubuntu PC)

Follow these steps to reproduce the entire Hadoop 3.3.6 pseudo-distributed setup and run all 3 milestones on any Windows 10/11 PC with WSL2 (Ubuntu) or native Ubuntu Linux.

---

## 1. Prerequisites
In your WSL Ubuntu terminal (or Linux shell), install OpenJDK 11 and OpenSSH:

```bash
sudo apt update && sudo apt install -y openjdk-11-jdk openssh-server wget
```

Enable passwordless SSH to `localhost` (required by Hadoop `start-dfs.sh` / `start-yarn.sh`):

```bash
sudo service ssh start
ssh-keygen -t rsa -P "" -f ~/.ssh/id_rsa
cat ~/.ssh/id_rsa.pub >> ~/.ssh/authorized_keys
chmod 600 ~/.ssh/authorized_keys
ssh -o StrictHostKeyChecking=no localhost echo "SSH_OK"
```

---

## 2. Install Apache Hadoop 3.3.6

```bash
wget https://dlcdn.apache.org/hadoop/common/hadoop-3.3.6/hadoop-3.3.6.tar.gz -O /tmp/hadoop-3.3.6.tar.gz
mkdir -p ~/hadoop ~/hadoop_data/namenode ~/hadoop_data/datanode
tar -xzf /tmp/hadoop-3.3.6.tar.gz -C ~/hadoop --strip-components=1
rm -f /tmp/hadoop-3.3.6.tar.gz
```

Add environment variables to `~/.bashrc` and reload it:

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

---

## 3. Configure Pseudo-Distributed Mode

**`~/hadoop/etc/hadoop/core-site.xml`**
```xml
<configuration>
    <property>
        <name>fs.defaultFS</name>
        <value>hdfs://localhost:9000</value>
    </property>
</configuration>
```

**`~/hadoop/etc/hadoop/hdfs-site.xml`**
```xml
<configuration>
    <property>
        <name>dfs.replication</name>
        <value>1</value>
    </property>
    <property>
        <name>dfs.namenode.name.dir</name>
        <value>file:///home/<YOUR_USER>/hadoop_data/namenode</value>
    </property>
    <property>
        <name>dfs.datanode.data.dir</name>
        <value>file:///home/<YOUR_USER>/hadoop_data/datanode</value>
    </property>
</configuration>
```

**`~/hadoop/etc/hadoop/mapred-site.xml`**
```xml
<configuration>
    <property>
        <name>mapreduce.framework.name</name>
        <value>yarn</value>
    </property>
    <property>
        <name>mapreduce.application.classpath</name>
        <value>$HADOOP_MAPRED_HOME/share/hadoop/mapreduce/*:$HADOOP_MAPRED_HOME/share/hadoop/mapreduce/lib/*</value>
    </property>
    <property>
        <name>yarn.app.mapreduce.am.env</name>
        <value>HADOOP_MAPRED_HOME=/home/<YOUR_USER>/hadoop</value>
    </property>
    <property>
        <name>mapreduce.map.env</name>
        <value>HADOOP_MAPRED_HOME=/home/<YOUR_USER>/hadoop</value>
    </property>
    <property>
        <name>mapreduce.reduce.env</name>
        <value>HADOOP_MAPRED_HOME=/home/<YOUR_USER>/hadoop</value>
    </property>
</configuration>
```

**`~/hadoop/etc/hadoop/yarn-site.xml`**
```xml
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
```
*(Replace `<YOUR_USER>` with your Linux username, e.g. `echo $USER`.)*

---

## 4. Format HDFS & Start Daemons

```bash
hdfs namenode -format
start-dfs.sh
start-yarn.sh
jps
```
You should see 5 daemons: `NameNode`, `DataNode`, `SecondaryNameNode`, `ResourceManager`, and `NodeManager`.
> **WSL2 Tip:** If `ResourceManager` exits when a non-interactive `wsl.exe` command closes, start it via SSH: `ssh localhost "$HADOOP_HOME/bin/yarn --daemon start resourcemanager"`.

---

## 5. Run All 3 Milestones

### Milestone 1: WordCount
```bash
hdfs dfs -mkdir -p /user/$USER/m1_input
hdfs dfs -put ~/hadoop/etc/hadoop/*.xml /user/$USER/m1_input/
hadoop jar ~/hadoop/share/hadoop/mapreduce/hadoop-mapreduce-examples-3.3.6.jar wordcount /user/$USER/m1_input /user/$USER/m1_output
hdfs dfs -cat /user/$USER/m1_output/part-r-00000 | head -n 20
```

### Milestone 2: Movie Average Rating
```bash
mkdir -p ~/m2_run && cd ~/m2_run
cp /path/to/src/MovieAverageRating.java .
javac -classpath "$(hadoop classpath)" -d . MovieAverageRating.java
jar cf MovieAverageRating.jar *.class

hdfs dfs -mkdir -p /user/$USER/m2_input
hdfs dfs -put /path/to/ratings.txt /user/$USER/m2_input/
hadoop jar MovieAverageRating.jar MovieAverageRating /user/$USER/m2_input /user/$USER/m2_output
hdfs dfs -get /user/$USER/m2_output/part-r-00000 ./movie_avg_ratings.txt
```

### Milestone 3: Twitter Sentiment Analysis
```bash
mkdir -p ~/m3_run && cd ~/m3_run
cp /path/to/src/SentimentAnalysis.java .
javac -classpath "$(hadoop classpath)" -d . SentimentAnalysis.java
jar cf SentimentAnalysis.jar *.class

tar -xzf /path/to/twitter.json.tar.gz -C .
hdfs dfs -mkdir -p /user/$USER/m3_input /user/$USER/m3_lexicon
hdfs dfs -put twitter.json /user/$USER/m3_input/
hdfs dfs -put /path/to/positive_words.txt /path/to/negative_words.txt /path/to/stop_words.txt /user/$USER/m3_lexicon/

hadoop jar SentimentAnalysis.jar SentimentAnalysis \
  /user/$USER/m3_input/twitter.json \
  /user/$USER/m3_output \
  /user/$USER/m3_lexicon/positive_words.txt \
  /user/$USER/m3_lexicon/negative_words.txt \
  /user/$USER/m3_lexicon/stop_words.txt

hdfs dfs -get /user/$USER/m3_output/positive-r-00000 ./positive_tweets.json
hdfs dfs -get /user/$USER/m3_output/negative-r-00000 ./negative_tweets.json
hdfs dfs -get /user/$USER/m3_output/neutral-r-00000 ./neutral_tweets.json
```
