import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.net.URI;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.LongWritable;
import org.apache.hadoop.io.NullWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.Mapper;
import org.apache.hadoop.mapreduce.Reducer;
import org.apache.hadoop.mapreduce.lib.input.FileInputFormat;
import org.apache.hadoop.mapreduce.lib.output.FileOutputFormat;
import org.apache.hadoop.mapreduce.lib.output.MultipleOutputs;
import org.apache.hadoop.mapreduce.lib.output.TextOutputFormat;

public class SentimentAnalysis {

    public static class SentimentMapper extends Mapper<LongWritable, Text, Text, Text> {
        private final Set<String> positiveWords = new HashSet<>();
        private final Set<String> negativeWords = new HashSet<>();
        private final Set<String> stopWords = new HashSet<>();
        private final ObjectMapper objectMapper = new ObjectMapper();
        private final Text outKey = new Text();
        private final Text outVal = new Text();
        private static final Pattern EDGE_PUNCT = Pattern.compile("^[^a-z0-9]+|[^a-z0-9+]+$");

        private void loadWordFile(String filename, Set<String> target) throws IOException {
            try (BufferedReader br = new BufferedReader(new FileReader(filename))) {
                String line;
                while ((line = br.readLine()) != null) {
                    String w = line.trim().toLowerCase();
                    if (!w.isEmpty()) {
                        target.add(w);
                    }
                }
            }
        }

        @Override
        protected void setup(Context context) throws IOException {
            URI[] cacheFiles = context.getCacheFiles();
            if (cacheFiles != null) {
                for (URI uri : cacheFiles) {
                    String path = uri.getPath();
                    String name = new Path(path).getName();
                    if ("positive_words.txt".equals(name)) {
                        loadWordFile(name, positiveWords);
                    } else if ("negative_words.txt".equals(name)) {
                        loadWordFile(name, negativeWords);
                    } else if ("stop_words.txt".equals(name)) {
                        loadWordFile(name, stopWords);
                    }
                }
            }
        }

        @Override
        public void map(LongWritable key, Text value, Context context)
                throws IOException, InterruptedException {
            String line = value.toString().trim();
            if (line.isEmpty()) {
                return;
            }
            try {
                JsonNode root = objectMapper.readTree(line);
                if (!(root instanceof ObjectNode)) {
                    return;
                }
                ObjectNode tweetNode = (ObjectNode) root;
                String text = tweetNode.hasNonNull("social_feed")
                        ? tweetNode.get("social_feed").asText("")
                        : "";

                int p = 0;
                int n = 0;
                String[] tokens = text.toLowerCase().split("\\s+");
                for (String raw : tokens) {
                    String token = EDGE_PUNCT.matcher(raw).replaceAll("");
                    if (token.isEmpty() || stopWords.contains(token)) {
                        continue;
                    }
                    if (positiveWords.contains(token)) {
                        p++;
                    }
                    if (negativeWords.contains(token)) {
                        n++;
                    }
                }

                double score = (double) (p - n) / (p + n + 1);
                String sentiment;
                if (score > 0.0) {
                    sentiment = "positive";
                } else if (score < 0.0) {
                    sentiment = "negative";
                } else {
                    sentiment = "neutral";
                }

                tweetNode.put("sentiment", sentiment);
                outKey.set(sentiment);
                outVal.set(objectMapper.writeValueAsString(tweetNode));
                context.write(outKey, outVal);
            } catch (Exception e) {
                // Skip malformed JSON lines
            }
        }
    }

    public static class SentimentReducer extends Reducer<Text, Text, NullWritable, Text> {
        private MultipleOutputs<NullWritable, Text> multipleOutputs;

        @Override
        protected void setup(Context context) {
            multipleOutputs = new MultipleOutputs<>(context);
        }

        @Override
        public void reduce(Text key, Iterable<Text> values, Context context)
                throws IOException, InterruptedException {
            String category = key.toString();
            for (Text val : values) {
                multipleOutputs.write(category, NullWritable.get(), val);
            }
        }

        @Override
        protected void cleanup(Context context) throws IOException, InterruptedException {
            multipleOutputs.close();
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 5) {
            System.err.println("Usage: SentimentAnalysis <input> <output> <pos_words> <neg_words> <stop_words>");
            System.exit(-1);
        }
        Configuration conf = new Configuration();
        Job job = Job.getInstance(conf, "Twitter Sentiment Analysis");
        job.setJarByClass(SentimentAnalysis.class);
        job.setMapperClass(SentimentMapper.class);
        job.setReducerClass(SentimentReducer.class);
        job.setNumReduceTasks(1);

        job.setMapOutputKeyClass(Text.class);
        job.setMapOutputValueClass(Text.class);
        job.setOutputKeyClass(NullWritable.class);
        job.setOutputValueClass(Text.class);

        job.addCacheFile(new Path(args[2]).toUri());
        job.addCacheFile(new Path(args[3]).toUri());
        job.addCacheFile(new Path(args[4]).toUri());

        FileInputFormat.addInputPath(job, new Path(args[0]));
        FileOutputFormat.setOutputPath(job, new Path(args[1]));

        MultipleOutputs.addNamedOutput(job, "positive", TextOutputFormat.class, NullWritable.class, Text.class);
        MultipleOutputs.addNamedOutput(job, "negative", TextOutputFormat.class, NullWritable.class, Text.class);
        MultipleOutputs.addNamedOutput(job, "neutral", TextOutputFormat.class, NullWritable.class, Text.class);

        System.exit(job.waitForCompletion(true) ? 0 : 1);
    }
}
