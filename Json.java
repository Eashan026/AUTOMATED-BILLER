import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal hand-written JSON helpers -- no external library (Gson/Jackson).
 *
 * parseFlatObject() handles flat, single-level objects. A bill request
 * body is slightly more complex -- it has a nested "items" array, e.g.:
 *
 *   {"customerName":"Amit","items":[{"productId":"P1","quantity":"2"}]}
 *
 * splitTopLevel() already tracks bracket depth ('{'/'[' vs '}'/']'), so
 * when parseFlatObject splits the outer object by top-level commas, the
 * entire "items":[...] array is kept together as one raw value string.
 * parseArrayOfObjects() then splits that array string into its individual
 * {"productId":...,"quantity":...} objects and parses each one.
 */
public class Json {

    public static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    public static Map<String, String> parseFlatObject(String json) {
        Map<String, String> map = new LinkedHashMap<>();
        if (json == null) return map;
        json = json.trim();
        if (json.startsWith("{")) json = json.substring(1);
        if (json.endsWith("}")) json = json.substring(0, json.length() - 1);

        for (String pair : splitTopLevel(json, ',')) {
            int colon = findTopLevelColon(pair);
            if (colon == -1) continue;
            String key = stripQuotes(pair.substring(0, colon).trim());
            String value = pair.substring(colon + 1).trim();
            if (!key.isEmpty()) map.put(key, stripQuotes(value));
        }
        return map;
    }

    public static List<Map<String, String>> parseArrayOfObjects(String json) {
        List<Map<String, String>> result = new ArrayList<>();
        if (json == null) return result;
        json = json.trim();
        if (json.startsWith("[")) json = json.substring(1);
        if (json.endsWith("]")) json = json.substring(0, json.length() - 1);

        for (String obj : splitTopLevel(json, ',')) {
            String trimmed = obj.trim();
            if (!trimmed.isEmpty()) result.add(parseFlatObject(trimmed));
        }
        return result;
    }

    private static int findTopLevelColon(String s) {
        boolean inQuotes = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' && (i == 0 || s.charAt(i - 1) != '\\')) inQuotes = !inQuotes;
            if (c == ':' && !inQuotes) return i;
        }
        return -1;
    }

    private static String stripQuotes(String s) {
        s = s.trim();
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            return s.substring(1, s.length() - 1).replace("\\\"", "\"").replace("\\\\", "\\");
        }
        return s;
    }

    // Splits a string on a delimiter, but only at bracket-depth 0 and
    // outside quotes -- so commas inside nested "[...]" or "{...}" values,
    // or inside quoted strings, don't break the split.
    private static List<String> splitTopLevel(String s, char delim) {
        List<String> parts = new ArrayList<>();
        int depth = 0;
        boolean inQuotes = false;
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' && (i == 0 || s.charAt(i - 1) != '\\')) inQuotes = !inQuotes;
            if (!inQuotes) {
                if (c == '{' || c == '[') depth++;
                if (c == '}' || c == ']') depth--;
            }
            if (c == delim && depth == 0 && !inQuotes) {
                parts.add(current.toString());
                current = new StringBuilder();
            } else {
                current.append(c);
            }
        }
        if (current.length() > 0) parts.add(current.toString());
        return parts;
    }
}
