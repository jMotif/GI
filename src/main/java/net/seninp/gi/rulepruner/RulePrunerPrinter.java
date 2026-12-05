package net.seninp.gi.rulepruner;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import com.beust.jcommander.JCommander;
import com.beust.jcommander.ParameterException;
import net.seninp.jmotif.sax.TSProcessor;
import net.seninp.util.StackTrace;

/**
 * Rule pruner experimentation.
 * 
 * @author psenin
 * 
 */
public class RulePrunerPrinter {

  //
  //
  // -b "10 200 10 2 10 1 2 10 1" -d
  // /media/Stock/tmp/ydata-labeled-time-series-anomalies-v1_0/A1Benchmark/real_22.csv.column -o
  // /media/Stock/tmp/test.out
  //
  //

  // constants and formatter
  //
  // private static final String COMMA = ",";
  private static final String CR = "\n";
  // private static final DecimalFormat dfPercent = (new DecimalFormat("0.00"));
  // private static final DecimalFormat dfSize = (new DecimalFormat("#.0000"));

  private static final String OUTPUT_HEADER = "window,paa,alphabet,approxDist,grammarSize,grammarRules,"
      + "compressedGrammarSize,prunedRules,isCovered,coverage\n";

  // the logger
  //
  // private static final Logger LOGGER = LoggerFactory.getLogger(RulePrunerPrinter.class);

  /**
   * Main runnable.
   * 
   * @param args parameters used.
   * @throws Exception if error occurs.
   */
  public static void main(String[] args) throws Exception {

    try {

      RulePrunerParameters params = new RulePrunerParameters();
      // an argument that starts with @ is taken literally, not as a file of arguments
      JCommander jct = JCommander.newBuilder().addObject(params).expandAtSign(false).build();

      if (0 == args.length) {
        jct.usage();
      }
      else {
        
        jct.parse(args);
        if (params.help) {
          jct.usage();
          return;
        }

        // get params printed
        //
        StringBuilder sb = new StringBuilder(1024);
        sb.append("Rule pruner CLI v.1").append(CR);
        sb.append("parameters:").append(CR);

        sb.append("  input file:           ").append(RulePrunerParameters.IN_FILE).append(CR);
        sb.append("  output file:          ").append(RulePrunerParameters.OUT_FILE).append(CR);
        sb.append("  SAX num. reduction:   ").append(RulePrunerParameters.SAX_NR_STRATEGY)
            .append(CR);
        sb.append("  SAX norm. threshold:  ").append(RulePrunerParameters.SAX_NORM_THRESHOLD)
            .append(CR);
        sb.append("  GI Algorithm:         ")
            .append(RulePrunerParameters.GI_ALGORITHM_IMPLEMENTATION).append(CR);
        sb.append("  Grid boundaries:      ").append(RulePrunerParameters.GRID_BOUNDARIES)
            .append(CR);

        if (!(Double.isNaN(RulePrunerParameters.SUBSAMPLING_FRACTION))) {
          sb.append("  Subsampling fraction: ").append(RulePrunerParameters.SUBSAMPLING_FRACTION)
              .append(CR);
        }

        // printer out the params before starting
        System.err.print(sb.toString());

        // read the data in
        String dataFName = RulePrunerParameters.IN_FILE;
        double[] ts = TSProcessor.readFileColumn(dataFName, 0, 0);

        // parse the boundaries params, checked while parsing, and check them against the series
        int[] boundaries = GridBoundariesValidator.toBoundaries(RulePrunerParameters.GRID_BOUNDARIES);
        try {
          GridBoundariesValidator.checkGridFitsSeries(boundaries, ts.length,
              RulePrunerParameters.SUBSAMPLING_FRACTION);
        }
        catch (IllegalArgumentException e) {
          throw new ParameterException(e.getMessage());
        }
        if (!(Double.isNaN(RulePrunerParameters.SUBSAMPLING_FRACTION))) {
          ts = Arrays.copyOfRange(ts, 0, GridBoundariesValidator.sampleLength(ts.length,
              RulePrunerParameters.SUBSAMPLING_FRACTION));
        }

        // printer out the params before starting
        System.err.println("  working with series of " + ts.length + " points ... " + CR);

        // create the output file
        try (BufferedWriter bw = new BufferedWriter(
            new FileWriter(new File(RulePrunerParameters.OUT_FILE)))) {
          bw.write(OUTPUT_HEADER);

          ArrayList<SampledPoint> res = new ArrayList<>();

          // we need to use this in the loop
          RulePruner rp = new RulePruner(ts);

          // iterate over the grid evaluating the grammar; the maxima are inclusive, and the loop
          // variables are long so that a maximum near Integer.MAX_VALUE cannot overflow them
          //
          for (long WINDOW_SIZE = boundaries[0]; WINDOW_SIZE <= boundaries[1]; WINDOW_SIZE += boundaries[2]) {
            for (long PAA_SIZE = boundaries[3]; PAA_SIZE <= boundaries[4]; PAA_SIZE += boundaries[5]) {

              // check for invalid cases
              if (PAA_SIZE > WINDOW_SIZE) {
                continue;
              }

              for (long ALPHABET_SIZE = boundaries[6]; ALPHABET_SIZE <= boundaries[7]; ALPHABET_SIZE += boundaries[8]) {

                SampledPoint p = rp.sample((int) WINDOW_SIZE, (int) PAA_SIZE, (int) ALPHABET_SIZE,
                    RulePrunerParameters.GI_ALGORITHM_IMPLEMENTATION,
                    RulePrunerParameters.SAX_NR_STRATEGY, RulePrunerParameters.SAX_NORM_THRESHOLD);

                bw.write(p.toLogString() + "\n");

                res.add(p);
              }
            }
          }

          Collections.sort(res, new ReductionSorter());

          System.out.println("\nApparently, the best parameters are " + res.get(0).toString());
        }

      }
    }
    catch (ParameterException e) {
      // a bad argument such as --threshold 0: print the reason, not a stack trace
      System.err.println(e.getMessage());
      System.exit(-1);
    }
    catch (Exception e) {
      System.err.println("error occured while parsing parameters " + Arrays.toString(args) + CR
          + StackTrace.toString(e));
      System.exit(-1);
    }

  }

}
