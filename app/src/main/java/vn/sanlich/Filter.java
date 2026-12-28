package vn.sanlich;
import java.text.Normalizer;

class Filter {
    // bỏ dấu, chữ thường, chỉ giữ chữ và số
    static String clean(String s) {
        String n = Normalizer.normalize(s.toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replace('đ', 'd');
        return " " + n.replaceAll("[^a-z0-9]+", " ").trim() + " ";
    }
    static boolean has(String text, String list) {
        for (String k : list.split(",")) {
            String c = clean(k);
            if (!c.trim().isEmpty() && text.contains(c)) return true;
        }
        return false;
    }
    static boolean match(String msg, String want, String skip) {
        String t = clean(msg);
        return has(t, want) && !has(t, skip);
    }
}
