package net.seninp.gi.logic;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;

/**
 * Data container for SAX rules. Provides an abstraction which is used for transferring grammars
 * from various algorithms to front-end GUI.
 * 
 * @author Manfred Lerner, seninp
 * 
 */
public class GrammarRuleRecord implements Serializable {

  /** The serial. */
  private static final long serialVersionUID = -6836200298737035047L;

  /* The rule number in Sequitur grammar. */
  private int ruleNumber;

  /* The rule string, this may contain non-terminal symbols. */
  private String ruleString;

  /* The expanded rule string, this contains only terminal symbols. */
  private String expandedRuleString;

  /* The indexes at which the rule occurs in the discretized time series. */
  private ArrayList<Integer> timeSeriesOccurrenceIndexes = new ArrayList<>();

  /* This rule intervals on the original time series. */
  private ArrayList<RuleInterval> ruleIntervals;

  /* The rule use frequency - how many time that rule is used by other rules. */
  private int ruleUsageFrequency;

  /* The rule level in the hierarchy */
  private int ruleLevel;

  /* The rule's minimal length. */
  private int minLength;

  /* The rule's maximal length. */
  private int maxLength;

  /* The rule mean length - i.e. mean value of all subsequences corresponding to the rule. */
  private Integer meanLength;

  /* The rule mean period - i.e. the mean length of intra-rule intervals. */
  private double period;

  /* The rule period error. */
  private double periodError;

  /* The rule yield - how many terminals it produces in extended form. */
  private int ruleYield;

  /**
   * Creates an empty record.
   */
  public GrammarRuleRecord() {
    super();
  }

  /**
   * Creates a copy of a record. The occurrence and interval lists are new lists, and the intervals
   * new objects, so changing the copy leaves the original as it was.
   *
   * @param other the record to copy.
   */
  public GrammarRuleRecord(GrammarRuleRecord other) {
    this.ruleNumber = other.ruleNumber;
    this.ruleString = other.ruleString;
    this.expandedRuleString = other.expandedRuleString;
    this.timeSeriesOccurrenceIndexes = new ArrayList<>(other.timeSeriesOccurrenceIndexes);
    if (null != other.ruleIntervals) {
      this.ruleIntervals = new ArrayList<>(other.ruleIntervals.size());
      for (RuleInterval ri : other.ruleIntervals) {
        this.ruleIntervals.add(
            new RuleInterval(ri.getId(), ri.getStart(), ri.getEnd(), ri.getCoverage()));
      }
    }
    this.ruleUsageFrequency = other.ruleUsageFrequency;
    this.ruleLevel = other.ruleLevel;
    this.minLength = other.minLength;
    this.maxLength = other.maxLength;
    this.meanLength = other.meanLength;
    this.period = other.period;
    this.periodError = other.periodError;
    this.ruleYield = other.ruleYield;
  }

  /**
   * @return the grammar's rule number.
   */
  public int ruleNumber() {
    return ruleNumber;
  }

  public Integer getMeanLength() {
    return meanLength;
  }

  public void setMeanLength(Integer length) {
    this.meanLength = length;
  }

  /**
   * @param ruleNum index of the rule
   */
  public void setRuleNumber(int ruleNum) {
    this.ruleNumber = ruleNum;
  }

  /**
   * @return frequency of the rule
   */
  public int getRuleUseFrequency() {
    return this.ruleUsageFrequency;
  }

  /**
   * @param ruleFrequency frequency of the rule
   */
  public void setRuleUseFrequency(int ruleFrequency) {
    this.ruleUsageFrequency = ruleFrequency;
  }

  /**
   * @return name of the rule, something like R1 or R30 etc.
   */
  public String getRuleName() {
    return "R" + this.ruleNumber;
  }

  /**
   * @return textual representation of the rule
   */
  public String getRuleString() {
    return ruleString;
  }

  /**
   * @param ruleString textual representation of the rule
   */
  public void setRuleString(String ruleString) {
    this.ruleString = ruleString;
  }

  /**
   * The rule's terminals, separated by a space. Sequitur's expanded strings end with a space and
   * RePair's do not; use {@link GIUtils#countWords(String)} to count the terminals.
   * 
   * @return expanded textual representation of the rule
   */
  public String getExpandedRuleString() {
    return expandedRuleString;
  }

  /**
   * @param expandedRuleString expanded textual representation of the rule
   */
  public void setExpandedRuleString(String expandedRuleString) {
    this.expandedRuleString = expandedRuleString;
  }

  public String occurrencesToString() {
    return Arrays.toString(this.timeSeriesOccurrenceIndexes
        .toArray(new Integer[this.timeSeriesOccurrenceIndexes.size()]));
  }

  public ArrayList<Integer> getOccurrences() {
    return this.timeSeriesOccurrenceIndexes;
  }

  public void setOccurrences(int[] indexes) {
    this.timeSeriesOccurrenceIndexes = new ArrayList<>();
    for (Integer idx : indexes) {
      this.timeSeriesOccurrenceIndexes.add(idx);
    }
  }

  public double getPeriod() {
    return period;
  }

  public void setPeriod(double period) {
    this.period = period;
  }

  public double getPeriodError() {
    return periodError;
  }

  public void setPeriodError(double periodError) {
    this.periodError = periodError;
  }

  /**
   * Set min and max lengths.
   * 
   * @param lengths the lengths to set.
   */
  public void setMinMaxLength(int[] lengths) {
    Arrays.sort(lengths);
    this.minLength = lengths[0];
    this.maxLength = lengths[lengths.length - 1];
  }

  /**
   * Returns a string of min and max values.
   * 
   * @return min and mas as a string.
   */
  public String minMaxLengthAsString() {
    return (String.valueOf(this.minLength) + " - " + String.valueOf(this.maxLength));
  }

  /**
   * Set the rule level.
   * 
   * @param ruleLevel the new rule level.
   */
  public void setRuleLevel(int ruleLevel) {
    this.ruleLevel = ruleLevel;
  }

  /**
   * The rule level.
   * 
   * @return the rule level.
   */
  public int getRuleLevel() {
    return this.ruleLevel;
  }

  /**
   * The rule yield: the number of terminals in the rule's expanded string, for Sequitur and RePair
   * alike (since 2.2.0; RePair reported one less before). Not computed for R0, which gets 0.
   * 
   * @return the rule yield.
   */
  public int getRuleYield() {
    return this.ruleYield;
  }

  public void setRuleYield(int ruleYield) {
    this.ruleYield = ruleYield;
  }

  public ArrayList<RuleInterval> getRuleIntervals() {
    if (null == this.ruleIntervals) {
      return new ArrayList<>();
    }
    return this.ruleIntervals;
  }

  public void setRuleIntervals(ArrayList<RuleInterval> resultIntervals) {
    this.ruleIntervals = resultIntervals;
  }

  public String toString() {
    return "R" + this.ruleNumber + " -> " + this.ruleString;
  }

  public int getRuleNumber() {
    return ruleNumber;
  }
}
