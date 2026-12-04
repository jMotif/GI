package net.seninp.gi.repair;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.TreeSet;

/**
 * Implements the priority queue for RePair.
 *
 * <p>
 * Digrams are ordered by frequency, highest first; among digrams of equal frequency, the one whose
 * leftmost occurrence in the current string comes first is first. A digram has one occurrence per
 * position, so two queued digrams never share a leftmost occurrence and the order is total. Each
 * frequency change carries the digram's new leftmost occurrence, so the queue never depends on
 * insertion or hash order. saxpy and jmotif-R use the same order.
 *
 * @author psenin
 *
 */
public class RepairPriorityQueue {

  // frequency descending, then leftmost occurrence ascending; the digram string makes the order
  // total for records built without an occurrence (the two-argument record constructor)
  private static final Comparator<RepairDigramRecord> ORDER = Comparator
      .comparingInt((RepairDigramRecord r) -> -r.freq).thenComparingInt(r -> r.first)
      .thenComparing(r -> r.str);

  // the queue; a record's freq and first must not change while it is in the set
  private TreeSet<RepairDigramRecord> queue = new TreeSet<RepairDigramRecord>(ORDER);

  // the "quick" pointers <digram string> -> <record>
  private HashMap<String, RepairDigramRecord> elements = new HashMap<String, RepairDigramRecord>();

  /**
   * Places an element in the queue based on its frequency and leftmost occurrence.
   *
   * @param digramRecord the digram record to place into.
   */
  public void enqueue(RepairDigramRecord digramRecord) {
    if (elements.containsKey(digramRecord.str)) {
      throw new IllegalArgumentException(
          "Element with payload " + digramRecord.str + " already exists in the queue...");
    }
    this.queue.add(digramRecord);
    this.elements.put(digramRecord.str, digramRecord);
  }

  /**
   * Returns the most frequently seen element; among equally frequent ones, the one with the
   * leftmost occurrence.
   *
   * @return the digram record from the top of the queue or a null.
   */
  public RepairDigramRecord dequeue() {
    RepairDigramRecord el = this.queue.pollFirst();
    if (null != el) {
      this.elements.remove(el.str);
    }
    return el;
  }

  /**
   * Returns the queue size.
   *
   * @return the number of elements in the queue.
   */
  public int size() {
    return this.elements.size();
  }

  /**
   * Peeks at the head element (doesn't remove it).
   *
   * @return the head element pointer.
   */
  public RepairDigramRecord peek() {
    return this.queue.isEmpty() ? null : this.queue.first();
  }

  /**
   * Checks if a digram is in the queue.
   *
   * @param digramStr the digram string.
   * @return true if it is present in the queue.
   */
  public boolean containsDigram(String digramStr) {
    return this.elements.containsKey(digramStr);
  }

  /**
   * Gets an element in the queue given its key.
   *
   * @param key the key to look for.
   * @return the element which corresponds to the key or null.
   */
  public RepairDigramRecord get(String key) {
    return this.elements.get(key);
  }

  /**
   * Updates a digram's frequency and keeps its leftmost occurrence. Below frequency 2 the digram is
   * evicted (it can no longer found a rule).
   *
   * @param digram the digram string.
   * @param newFreq new frequency.
   * @return the pointer onto the updated element, or null if evicted / absent.
   */
  public RepairDigramRecord updateDigramFrequency(String digram, int newFreq) {
    RepairDigramRecord el = this.elements.get(digram);
    if (null == el) {
      return null;
    }
    return updateDigramFrequency(digram, newFreq, el.first);
  }

  /**
   * Updates a digram's frequency and leftmost occurrence. Below frequency 2 the digram is evicted
   * (it can no longer found a rule).
   *
   * @param digram the digram string.
   * @param newFreq new frequency.
   * @param newFirst the position of the digram's leftmost occurrence in the current string.
   * @return the pointer onto the updated element, or null if evicted / absent.
   */
  public RepairDigramRecord updateDigramFrequency(String digram, int newFreq, int newFirst) {

    RepairDigramRecord el = this.elements.get(digram);
    if (null == el) {
      return null;
    }

    // trivial case
    if (newFreq == el.freq && newFirst == el.first) {
      return el;
    }

    this.queue.remove(el);

    // evict if the frequency dropped below 2
    if (2 > newFreq) {
      this.elements.remove(digram);
      return null;
    }

    el.freq = newFreq;
    el.first = newFirst;
    this.queue.add(el);
    return el;
  }

  /**
   * Translates the queue into an array list in priority order (debug / inspection).
   *
   * @return an array list (sorted by priority) of elements (live copy).
   */
  public ArrayList<RepairDigramRecord> toList() {
    return new ArrayList<RepairDigramRecord>(this.queue);
  }

  /*
   * (non-Javadoc) Debug message.
   *
   * @see java.lang.Object#toString()
   */
  public String toString() {
    StringBuffer sb = new StringBuffer("priority queue of ").append(this.elements.size())
        .append(" nodes:\n");
    int nodeCounter = 0;
    for (RepairDigramRecord r : this.queue) {
      sb.append(nodeCounter++).append(": ").append(r.str).append(" : ").append(r.freq)
          .append("\n");
    }
    return sb.toString();
  }

}
