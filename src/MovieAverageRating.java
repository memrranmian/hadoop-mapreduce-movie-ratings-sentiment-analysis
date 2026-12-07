import java.io.IOException;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.DoubleWritable;
import org.apache.hadoop.io.LongWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.Mapper;
import org.apache.hadoop.mapreduce.Reducer;
import org.apache.hadoop.mapreduce.lib.input.FileInputFormat;
import org.apache.hadoop.mapreduce.lib.output.FileOutputFormat;

public class MovieAverageRating {

    public static class RatingMapper extends Mapper<LongWritable, Text, Text, Text> {
        private final Text movieId = new Text();
        private final Text sumCount = new Text();

        @Override
        public void map(LongWritable key, Text value, Context context)
                throws IOException, InterruptedException {
            String line = value.toString().trim();
            if (line.isEmpty()) {
                return;
            }
            String[] parts = line.split(",");
            if (parts.length < 3) {
                return;
            }
            try {
                String mId = parts[1].trim();
                double rating = Double.parseDouble(parts[2].trim());
                movieId.set(mId);
                sumCount.set(rating + ",1");
                context.write(movieId, sumCount);
            } catch (NumberFormatException e) {
                // Skip header or malformed lines
            }
        }
    }

    public static class RatingCombiner extends Reducer<Text, Text, Text, Text> {
        private final Text outVal = new Text();

        @Override
        public void reduce(Text key, Iterable<Text> values, Context context)
                throws IOException, InterruptedException {
            double sum = 0.0;
            long count = 0;
            for (Text val : values) {
                String[] parts = val.toString().split(",");
                sum += Double.parseDouble(parts[0]);
                count += Long.parseLong(parts[1]);
            }
            outVal.set(sum + "," + count);
            context.write(key, outVal);
        }
    }

    public static class RatingReducer extends Reducer<Text, Text, Text, DoubleWritable> {
        private final DoubleWritable avgRating = new DoubleWritable();

        @Override
        public void reduce(Text key, Iterable<Text> values, Context context)
                throws IOException, InterruptedException {
            double sum = 0.0;
            long count = 0;
            for (Text val : values) {
                String[] parts = val.toString().split(",");
                sum += Double.parseDouble(parts[0]);
                count += Long.parseLong(parts[1]);
            }
            if (count > 0) {
                double avg = Math.round((sum / count) * 10000.0) / 10000.0;
                avgRating.set(avg);
                context.write(key, avgRating);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            System.err.println("Usage: MovieAverageRating <input path> <output path>");
            System.exit(-1);
        }
        Configuration conf = new Configuration();
        Job job = Job.getInstance(conf, "Movie Average Rating");
        job.setJarByClass(MovieAverageRating.class);
        job.setMapperClass(RatingMapper.class);
        job.setCombinerClass(RatingCombiner.class);
        job.setReducerClass(RatingReducer.class);
        job.setMapOutputKeyClass(Text.class);
        job.setMapOutputValueClass(Text.class);
        job.setOutputKeyClass(Text.class);
        job.setOutputValueClass(DoubleWritable.class);
        FileInputFormat.addInputPath(job, new Path(args[0]));
        FileOutputFormat.setOutputPath(job, new Path(args[1]));
        System.exit(job.waitForCompletion(true) ? 0 : 1);
    }
}
