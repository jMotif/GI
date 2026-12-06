package net.seninp.gi.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

/**
 * I use this for temporal fixtures.
 * 
 * @author psenin
 * 
 */
public class GIUtils {

  /**
   * Constructor.
   */
  private GIUtils() {
    assert true;
  }

  /**
   * Computes the mean value.
   * 
   * @param values array of values.
   * @return the mean value.
   */
  public static double mean(int[] values) {
    double sum = 0.0;
    for (int i : values) {
      sum = sum + (double) i;
    }
    return sum / (double) values.length;

  }

  /**
   * Checks the tokens of a string given to Sequitur or RePair, before any inference. Rule strings
   * name rules "R" plus a number, Sequitur names its non-terminals by the integer 100000 plus the
   * rule index, and both algorithms expand R0 by searching its string for {@code R}, so a token
   * that contains {@code R} anywhere, is an integer of 100000 or more, or contains {@code $} or
   * {@code \} would be read as a rule or break the expansion; it is rejected. SAX words (lower-case
   * letters) always pass.
   *
   * @param input the space-separated tokens; null passes.
   * @throws IllegalArgumentException naming the first token that fails, and its position.
   */
  public static void checkTokens(String input) {
    if (null == input) {
      return;
    }
    StringTokenizer st = new StringTokenizer(input, " ");
    int position = 0;
    while (st.hasMoreTokens()) {
      String token = st.nextToken();
      String reason = null;
      if (token.indexOf('R') >= 0) {
        reason = "contains R";
      }
      else if (token.indexOf('$') >= 0 || token.indexOf('\\') >= 0) {
        reason = "contains $ or \\";
      }
      else if (isIntegerOf100000OrMore(token)) {
        reason = "is an integer of 100000 or more";
      }
      if (null != reason) {
        throw new IllegalArgumentException("token '" + token + "' at position " + position + " "
            + reason + ": Sequitur and RePair reserve such tokens for rule names");
      }
      position++;
    }
  }

  /**
   * Tells whether the token is an integer of 100000 or more: ASCII digits after an optional plus
   * sign, leading zeros allowed.
   *
   * @param token a non-empty token.
   * @return true if it is.
   */
  private static boolean isIntegerOf100000OrMore(String token) {
    int i = token.charAt(0) == '+' ? 1 : 0;
    if (i == token.length()) {
      return false;
    }
    for (int k = i; k < token.length(); k++) {
      if (token.charAt(k) < '0' || token.charAt(k) > '9') {
        return false;
      }
    }
    // skip leading zeros; six or more remaining digits is 100000 or more
    while (i < token.length() && token.charAt(i) == '0') {
      i++;
    }
    return token.length() - i >= 6;
  }

  /**
   * Counts the words (terminals) in an expanded rule string. Sequitur's expanded strings end with
   * a space and RePair's do not; both give the same count.
   * 
   * @param str the space-separated string.
   * @return the number of words, 0 for a null or blank string.
   */
  public static int countWords(String str) {
    if (null == str || str.trim().isEmpty()) {
      return 0;
    }
    return str.trim().split("\\s+").length;
  }

  /**
   * Maps a rule occurrence in the SAX string onto the time series interval it covers, for SAX
   * words made with a sliding window. Sequitur and RePair both build rule intervals with this
   * method.
   *
   * <p>
   * The word at string index {@code i} starts at series position {@code wordStarts.get(i)}. With
   * numerosity reduction (EXACT, MINDIST) it stands for every window from its own start up to, not
   * including, the start of the next kept word; with NONE, for its own window only. The interval is
   * the union of all windows the occurrence's words stand for: it starts at the first word's start
   * and ends, exclusive, at {@code wordStarts.get(i + wordCount) + windowSize - 1}, the end of the
   * last window before the next word. An occurrence that ends with the last word ends at the
   * series end. The end is clamped at {@code seriesLength}.
   *
   * @param wordStarts the series position of each word, in string order
   *        ({@code SAXRecords.getAllIndices()}).
   * @param firstWord the string index of the occurrence's first word.
   * @param wordCount the number of words in the occurrence (the rule's yield).
   * @param windowSize the sliding window size.
   * @param seriesLength the time series length.
   * @return the interval, 0-based, start inclusive, end exclusive.
   */
  public static RuleInterval toTimeSeriesInterval(List<Integer> wordStarts, int firstWord,
      int wordCount, int windowSize, int seriesLength) {
    int start = wordStarts.get(firstWord);
    int nextWord = firstWord + wordCount;
    int end = seriesLength;
    if (nextWord < wordStarts.size()) {
      end = Math.min(seriesLength, wordStarts.get(nextWord) + windowSize - 1);
    }
    return new RuleInterval(start, end);
  }

  /**
   * Run a quick scan along the time series coverage to find a zeroed intervals.
   * 
   * @param coverageArray the coverage to analyze.
   * @return set of zeroed intervals (if found).
   */
  public static List<RuleInterval> getZeroIntervals(int[] coverageArray) {

    ArrayList<RuleInterval> res = new ArrayList<>();

    int start = -1;
    boolean inInterval = false;
    int intervalsCounter = -1;

    // slide over the array from left to the right
    //
    for (int i = 0; i < coverageArray.length; i++) {

      if (0 == coverageArray[i] && !inInterval) {
        start = i;
        inInterval = true;
      }

      if (coverageArray[i] > 0 && inInterval) {
        res.add(new RuleInterval(intervalsCounter, start, i, 0));
        inInterval = false;
        intervalsCounter--;
      }

    }

    // we need to check for the last interval here
    //
    if (inInterval) {
      res.add(new RuleInterval(intervalsCounter, start, coverageArray.length, 0));
    }

    return res;
  }

  /**
   * Computes which fraction of the time series is covered by the rules set.
   * 
   * @param seriesLength the time series length.
   * @param rules the grammar rules set.
   * @return a fraction covered by the rules.
   */
  public static double getCoverAsFraction(int seriesLength, GrammarRules rules) {

    boolean[] coverageArray = new boolean[seriesLength];

    for (GrammarRuleRecord rule : rules) {
      if (0 == rule.ruleNumber()) {
        continue;
      }
      ArrayList<RuleInterval> arrPos = rule.getRuleIntervals();
      for (RuleInterval saxPos : arrPos) {
        int startPos = saxPos.getStart();
        int endPos = saxPos.getEnd();
        for (int j = startPos; j < endPos; j++) {
          coverageArray[j] = true;
        }
      }
    }

    int coverSum = 0;
    for (int i = 0; i < seriesLength; i++) {
      if (coverageArray[i]) {
        coverSum++;
      }
    }
    return (double) coverSum / (double) seriesLength;
  }

  /**
   * Gets the mean rule coverage.
   * 
   * @param length the original time-series length.
   * @param rules the grammar rules set.
   * @return the mean rule coverage.
   */
  public static double getMeanRuleCoverage(int length, GrammarRules rules) {
    // get the coverage array
    //
    int[] coverageArray = new int[length];
    for (GrammarRuleRecord rule : rules) {
      if (0 == rule.ruleNumber()) {
        continue;
      }
      ArrayList<RuleInterval> arrPos = rule.getRuleIntervals();
      for (RuleInterval saxPos : arrPos) {
        int startPos = saxPos.getStart();
        int endPos = saxPos.getEnd();
        for (int j = startPos; j < endPos; j++) {
          coverageArray[j] = coverageArray[j] + 1;
        }
      }
    }
    // int minCoverage = 0;
    // int maxCoverage = 0;
    int coverageSum = 0;
    for (int i : coverageArray) {
      coverageSum += i;
      // if (i < minCoverage) {
      // minCoverage = i;
      // }
      // if (i > maxCoverage) {
      // maxCoverage = i;
      // }
    }
    return (double) coverageSum / (double) length;
  }

}
