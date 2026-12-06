package net.seninp.gi.repair;

import net.seninp.jmotif.sax.datastructure.SAXRecords;

/**
 * Implements RePair.
 * 
 * @author psenin
 * 
 */
public final class RePairFactory {

  private static final String SPACE = " ";

  // the logger
  //
  // private static final Logger LOGGER = LoggerFactory.getLogger(RePairFactory.class);

  /**
   * Disable constructor.
   */
  private RePairFactory() {
    assert true;
  }

  /**
   * Builds a repair grammar given a set of SAX records.
   * 
   * @param saxRecords the records to process.
   * 
   * @return the grammar.
   */
  public static RePairGrammar buildGrammar(SAXRecords saxRecords) {

    RePairGrammar grammar = NewRepair.parse(saxRecords.getSAXString(SPACE));

    return grammar;

  }

  /**
   * Builds a grammar given a string of terminals delimeted by space.
   * 
   * @param inputString the input string.
   * @return the RePair grammar.
   * @throws IllegalArgumentException if a token starts with R, is an integer of 100000 or more,
   *     or contains $ or \ (see {@link net.seninp.gi.logic.GIUtils#checkTokens(String)}).
   */
  public static RePairGrammar buildGrammar(String inputString) {

    RePairGrammar grammar = NewRepair.parse(inputString);

    return grammar;

  }

}
