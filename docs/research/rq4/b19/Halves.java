import io.github.youndie.pisar.pipeline.*;
import java.io.*; import java.nio.file.*; import java.util.*;
public class Halves {
  record Turn(double s, double e, String who) {}
  static float[] norm(float[] v) { double n = 0; for (float x : v) n += x * x; n = Math.sqrt(n); float[] o = new float[v.length]; for (int i = 0; i < v.length; i++) o[i] = (float) (v[i] / n); return o; }
  static double cos(float[] a, float[] b) { double d = 0; for (int i = 0; i < a.length; i++) d += a[i] * b[i]; return d; }
  static float[] embedOf(WeSpeakerDiarizer d, float[] audio, List<Turn> turns) {
    turns.sort((x, y) -> Double.compare(y.e - y.s, x.e - x.s));
    List<float[]> parts = new ArrayList<>(); int total = 0;
    for (Turn t : turns) { if (total >= 20 * 16000) break; int a = (int) (t.s * 16000), b = Math.min((int) (t.e * 16000), audio.length); int n = Math.min(b - a, 20 * 16000 - total); if (n <= 0) continue; parts.add(Arrays.copyOfRange(audio, a, a + n)); total += n; }
    float[] all = new float[total]; int at = 0; for (float[] p : parts) { System.arraycopy(p, 0, all, at, p.length); at += p.length; }
    return norm(d.embed(all));
  }
  public static void main(String[] args) throws Exception {
    // The B-34 cache: CACHE, or ~/.cache/pisar-research.
    String M = System.getenv().getOrDefault("CACHE", System.getProperty("user.home") + "/.cache/pisar-research");
    var d = new WeSpeakerDiarizer(new File(M + "/models/sherpa-onnx-pyannote-segmentation-3-0/model.int8.onnx"), new File(M + "/models/wespeaker-resnet34-lm/wespeaker_en_voxceleb_resnet34_LM.onnx"), 0.9f, 4);
    Map<String, float[]> first = new LinkedHashMap<>(), second = new LinkedHashMap<>();
    for (String m : new String[]{"ES2004a", "TS3003a"}) {
      var wav = new PcmWav(new File(M + "/ami/" + m + ".wav")); float[] audio = wav.mono(0, (int) wav.getFrames()); double half = wav.getSeconds() / 2;
      Map<String, List<Turn>> a = new TreeMap<>(), b = new TreeMap<>();
      for (String line : Files.readAllLines(Path.of(M + "/ami/" + m + ".rttm"))) { String[] p = line.split(" "); double s = Double.parseDouble(p[3]), e = s + Double.parseDouble(p[4]); var t = new Turn(s, e, p[7]); (s < half ? a : b).computeIfAbsent(m + "/" + p[7], k -> new ArrayList<>()).add(t); }
      for (var k : a.keySet()) if (b.containsKey(k)) { first.put(k, embedOf(d, audio, a.get(k))); second.put(k, embedOf(d, audio, b.get(k))); }
    }
    System.out.println("later voice, best enrolled, cos, same speaker's cos, highest other cos");
    for (var k : second.keySet()) {
      String best = null; double bc = -2, same = cos(second.get(k), first.get(k)), other = -2;
      for (var e : first.keySet()) { double c = cos(second.get(k), first.get(e)); if (c > bc) { bc = c; best = e; } if (!e.equals(k)) other = Math.max(other, c); }
      System.out.printf(Locale.ROOT, "%s\t%s\t%.3f\t%.3f\t%.3f%n", k, best, bc, same, other);
    }
  }
}
