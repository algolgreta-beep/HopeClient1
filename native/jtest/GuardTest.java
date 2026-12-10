public class GuardTest {
  public static void main(String[] a) throws Exception {
    System.load("C:/Users/PC/Desktop/Apple-1_21_11-master/native/build/hopeguard-local.dll");
    System.out.println("ping=" + dev.hope.guard.Guard.ping());
    String hwid = dev.hope.guard.Guard.hwid();
    byte[] t = dev.hope.guard.Guard.unlock("HOPE-5XBE-38SS", hwid);
    System.out.println("unlock.len=" + (t==null?-1:t.length));
    if (t!=null && t.length>0) System.out.println("blob=" + new String(t, java.nio.charset.StandardCharsets.UTF_8));
    byte[] bad = dev.hope.guard.Guard.unlock("HOPE-5XBE-38SS", "other_machine_hwid");
    System.out.println("wrong-hwid.len=" + (bad==null?-1:bad.length) + "  (0 = привязка ок)");
    byte[] nokey = dev.hope.guard.Guard.unlock("HOPE-ZZZZ-ZZZZ", hwid);
    System.out.println("bad-key.len=" + (nokey==null?-1:nokey.length) + "  (0 = чужой ключ отбит)");
  }
}
