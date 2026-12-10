package dev.wtfpolar;
public class Helper {
  public enum Mode { A, B }
  public static String greet(String who){ return "hello-" + who + "-" + Mode.A; }
}
