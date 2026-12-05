package net.seninp.gi.rulepruner;

import java.util.ArrayList;
import java.util.List;
import com.beust.jcommander.Parameter;
import net.seninp.gi.GIAlgorithm;
import net.seninp.gi.cli.NormalizationThresholdValidator;
import net.seninp.gi.cli.UnknownArgumentValidator;
import net.seninp.jmotif.sax.NumerosityReductionStrategy;

/**
 * Parameters accepted by the bitmap printer and their default values.
 * 
 * @author psenin
 * 
 */
public class RulePrunerParameters {

  // general setup
  //
  @Parameter(validateWith = UnknownArgumentValidator.class)
  public List<String> parameters = new ArrayList<>();

  @Parameter(names = { "--help", "-h" }, help = true, description = "Print this usage text")
  public boolean help;

  // dataset
  //
  @Parameter(names = { "--data", "-d" }, description = "The input file name", required = true)
  public static String IN_FILE;

  // output
  //
  @Parameter(names = { "--out", "-o" }, description = "The output file name", required = true)
  public static String OUT_FILE;

  // discretization parameters
  //
  @Parameter(names = "--strategy", description = "SAX numerosity reduction strategy")
  public static NumerosityReductionStrategy SAX_NR_STRATEGY = NumerosityReductionStrategy.EXACT;

  @Parameter(names = "--threshold", description = "SAX normalization threshold, finite and > 0",
      validateValueWith = NormalizationThresholdValidator.class)
  public static double SAX_NORM_THRESHOLD = 0.01;

  // GI parameter
  //
  @Parameter(names = { "--algorithm", "-a" }, description = "algorithm to use")
  public static GIAlgorithm GI_ALGORITHM_IMPLEMENTATION = GIAlgorithm.SEQUITUR;

  // sub-sampling parameter
  //
  @Parameter(names = {
      "--subsample" }, description = "subsampling fraction in (0, 1] for longer time series",
      validateValueWith = SubsamplingFractionValidator.class)
  public static Double SUBSAMPLING_FRACTION = Double.NaN;

  // grid boundaries for discretization parameters
  //
  @Parameter(names = { "--bounds",
      "-b" }, description = "grid boundaries (Wmin Wmax Wstep Pmin Pmax Pstep Amin Amax Astep)",
      validateValueWith = GridBoundariesValidator.class)
  public static String GRID_BOUNDARIES = "10 100 10 10 50 10 2 12 2";

}
