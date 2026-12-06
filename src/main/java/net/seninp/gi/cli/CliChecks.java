package net.seninp.gi.cli;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Checks that TS2Grammar and RulePrunerPrinter make after parsing their options, and the one
 * write of their output file. A missing input, an output that cannot be written or a series of
 * NaN only stops the run with one error line before any work, and a failed write leaves no
 * half-written file. The file checks and their messages are those of jmotif-sax 2.1.0's
 * CLIFiles; GI wrote its own copy while it pinned jmotif-sax 2.0.3.
 */
public final class CliChecks {

  private CliChecks() {
    assert true;
  }

  /**
   * Checks that the input file exists, is not a directory and can be read.
   *
   * @param name the file name, as given on the command line.
   * @throws IOException if the file cannot be read; the message names it and says why.
   */
  public static void checkInput(String name) throws IOException {
    if (name.isEmpty()) {
      throw new IOException("cannot read input file: the name is empty");
    }
    Path path = Paths.get(name);
    String prefix = "cannot read input file " + name + ": ";
    if (!Files.exists(path)) {
      throw new IOException(prefix + "no such file");
    }
    if (Files.isDirectory(path)) {
      throw new IOException(prefix + "it is a directory");
    }
    if (!Files.isReadable(path)) {
      throw new IOException(prefix + "permission denied");
    }
  }

  /**
   * Checks that the output file can be written: it is a writable file, or it does not exist and
   * its directory exists and is writable. Nothing is created.
   *
   * @param name the file name, as given on the command line.
   * @throws IOException if the file cannot be written; the message names it and says why.
   */
  public static void checkOutput(String name) throws IOException {
    if (name.isEmpty()) {
      throw new IOException("cannot write output file: the name is empty");
    }
    Path path = Paths.get(name);
    String prefix = "cannot write output file " + name + ": ";
    if (Files.isDirectory(path)) {
      throw new IOException(prefix + "it is a directory");
    }
    if (Files.exists(path)) {
      if (!Files.isWritable(path)) {
        throw new IOException(prefix + "permission denied");
      }
      return;
    }
    Path dir = path.toAbsolutePath().getParent();
    if (null == dir || !Files.exists(dir)) {
      throw new IOException(prefix + "no such directory " + dir);
    }
    if (!Files.isDirectory(dir)) {
      throw new IOException(prefix + dir + " is not a directory");
    }
    if (!Files.isWritable(dir)) {
      throw new IOException(prefix + "permission denied");
    }
  }

  /**
   * Rejects a series in which every value is NaN, with jmotif-sax 2.1.0's message, before any
   * work. Such a series cannot be imputed; with jmotif-sax 2.0.3 the CLIs ran on it and exited 0.
   *
   * @param series the series read.
   * @throws IllegalArgumentException if the series is not empty and every value is NaN.
   */
  public static void checkNotAllNaN(double[] series) {
    for (double v : series) {
      if (!Double.isNaN(v)) {
        return;
      }
    }
    if (series.length > 0) {
      throw new IllegalArgumentException(
          "unable to impute NaN: all " + series.length + " values of the series are NaN");
    }
  }

  /**
   * Writes the whole output in one go. If the write fails, the partial file is deleted, so the
   * run leaves no half-written output.
   *
   * @param name the file name, as given on the command line.
   * @param content the text to write.
   * @throws IOException if the file cannot be written; the message names it.
   */
  public static void writeOutput(String name, String content) throws IOException {
    Path path = Paths.get(name);
    try (BufferedWriter bw = Files.newBufferedWriter(path, Charset.defaultCharset())) {
      bw.write(content);
    }
    catch (IOException e) {
      Files.deleteIfExists(path);
      throw new IOException("cannot write output file " + name + ": " + e.getMessage(), e);
    }
  }

}
