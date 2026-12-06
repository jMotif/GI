package net.seninp.gi.cli;

import java.util.ArrayList;
import java.util.List;
import com.beust.jcommander.Parameter;
import net.seninp.gi.GIAlgorithm;
import net.seninp.jmotif.sax.NumerosityReductionStrategy;

/**
 * Implements a parameters template for CLI conversion.
 * 
 * @author psenin
 * 
 */
public class TS2GrammarParameters {

  // general setup
  //
  @Parameter(validateWith = UnknownArgumentValidator.class)
  public List<String> parameters = new ArrayList<>();

  @Parameter(names = { "--help", "-h" }, help = true, description = "Print this usage text")
  public boolean help;

  // dataset
  //
  @Parameter(names = { "--data_in", "-d" }, description = "The input file name",
      required = true)
  public static String IN_FILE;

  // output
  //
  @Parameter(names = { "--data_out", "-o" }, description = "The output file name",
      required = true)
  public static String OUT_FILE;

  // GI parameter
  //
  @Parameter(names = { "--gi", "-g" }, description = "GI algorithm to use")
  public static GIAlgorithm GI_ALGORITHM_IMPLEMENTATION = GIAlgorithm.SEQUITUR;

  // discretization parameters
  //
  @Parameter(names = { "--window_size", "-w" }, description = "Sliding window size, at least 2",
      validateValueWith = SaxSizeValidator.Window.class)
  public static int SAX_WINDOW_SIZE = 30;

  @Parameter(names = { "--word_size", "-p" },
      description = "PAA word size, at least 1 and at most the window size",
      validateValueWith = SaxSizeValidator.Paa.class)
  public static int SAX_PAA_SIZE = 6;

  @Parameter(names = { "--alphabet_size", "-a" }, description = "SAX alphabet size, 2 to 20",
      validateValueWith = SaxSizeValidator.Alphabet.class)
  public static int SAX_ALPHABET_SIZE = 4;

  @Parameter(names = "--strategy", description = "Numerosity reduction strategy")
  public static NumerosityReductionStrategy SAX_NR_STRATEGY = NumerosityReductionStrategy.NONE;

  @Parameter(names = "--threshold", description = "Normalization threshold, finite and > 0",
      validateValueWith = NormalizationThresholdValidator.class)
  public static double SAX_NORM_THRESHOLD = 0.01;

}
