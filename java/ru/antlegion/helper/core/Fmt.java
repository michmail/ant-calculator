package ru.antlegion.helper.core;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Ant Legion Helper — форматирование и разбор чисел ровно как в JavaScript (buff.js сайта).
 *
 * Нигде не используется String.format и любые зависящие от локали API: на русской локали
 * устройства десятичный разделитель был бы запятой, а на сайте всегда точка.
 * Java 8, без Android, без внешних библиотек, без статического изменяемого состояния.
 */
public final class Fmt {
    private Fmt() { }

    // ------------------------------------------------------------------ Number.prototype.toFixed

    /**
     * Аналог {@code x.toFixed(digits)} (digits 0..100): точная десятичная запись числа,
     * округление «половина вверх» по модулю, знак «-» ставится всегда, когда x &lt; 0
     * (даже если результат нулевой: (-0.01).toFixed(1) === "-0.0"), -0 даёт без знака,
     * NaN → "NaN", |x| ≥ 1e21 → обычный toString ("1e+21", "Infinity", "-Infinity").
     */
    public static String toFixed(double x, int digits) {
        if (x != x) return "NaN";
        boolean neg = x < 0;
        double a = neg ? -x : x;
        if (a >= 1e21) return (neg ? "-" : "") + jsToString(a);
        String s = new BigDecimal(a).setScale(digits, RoundingMode.HALF_UP).toPlainString();
        return neg ? "-" + s : s;
    }

    // ------------------------------------------------------------------ Number.prototype.toString

    /** Аналог {@code String(x)} / {@code x.toString()} для числа JS (кратчайшая запись, экспонента как в V8). */
    public static String jsToString(double x) {
        if (x != x) return "NaN";
        if (x == 0) return "0"; // и +0, и -0
        if (x == Double.POSITIVE_INFINITY) return "Infinity";
        if (x == Double.NEGATIVE_INFINITY) return "-Infinity";
        boolean neg = x < 0;
        double a = neg ? -x : x;

        BigDecimal exact = new BigDecimal(a);
        BigDecimal best = null;
        for (int p = 1; p <= 17 && best == null; p++) {
            BigDecimal lo = exact.round(new MathContext(p, RoundingMode.DOWN));
            BigDecimal hi = exact.round(new MathContext(p, RoundingMode.UP));
            boolean loOk = roundTrips(lo, a);
            boolean hiOk = roundTrips(hi, a);
            if (loOk && hiOk) {
                int c = exact.subtract(lo).compareTo(hi.subtract(exact));
                if (c < 0) best = lo;
                else if (c > 0) best = hi;
                else best = lo.unscaledValue().testBit(0) ? hi : lo; // ничья — чётное
            } else if (loOk) {
                best = lo;
            } else if (hiOk) {
                best = hi;
            }
        }
        if (best == null) best = exact.round(new MathContext(17, RoundingMode.HALF_EVEN));

        BigDecimal st = best.stripTrailingZeros();
        String digits = st.unscaledValue().toString();
        int k = digits.length();
        int n = k - st.scale(); // значение = 0.digits × 10^n

        StringBuilder sb = new StringBuilder();
        if (neg) sb.append('-');
        if (k <= n && n <= 21) {
            sb.append(digits);
            for (int i = 0; i < n - k; i++) sb.append('0');
        } else if (0 < n && n <= 21) {
            sb.append(digits, 0, n).append('.').append(digits, n, k);
        } else if (-6 < n && n <= 0) {
            sb.append("0.");
            for (int i = 0; i < -n; i++) sb.append('0');
            sb.append(digits);
        } else {
            int e = n - 1;
            String es = (e < 0 ? "-" : "+") + Math.abs(e);
            if (k == 1) {
                sb.append(digits).append('e').append(es);
            } else {
                sb.append(digits.charAt(0)).append('.').append(digits, 1, k).append('e').append(es);
            }
        }
        return sb.toString();
    }

    private static boolean roundTrips(BigDecimal c, double a) {
        return Double.parseDouble(c.toString()) == a;
    }

    // ------------------------------------------------------------------ cleanDecimal / formatNumber (buff.js)

    /** cleanDecimal из buff.js: «5.00» → «5», «5.10» → «5.1»; остальное без изменений. null → «0». */
    public static String cleanDecimal(String numStr) {
        if (numStr == null) return "0";
        int dot = numStr.indexOf('.');
        if (dot != -1 && numStr.indexOf('.', dot + 1) == -1) { // ровно две части после split('.')
            String a = numStr.substring(0, dot);
            String b = numStr.substring(dot + 1);
            if (b.length() > 0 && allZeros(b)) return a;
            if (b.length() == 2 && b.charAt(1) == '0') return a + "." + b.charAt(0);
        }
        return numStr;
    }

    private static boolean allZeros(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) != '0') return false;
        }
        return true;
    }

    /** cleanDecimal(num.toString()) */
    public static String cleanDecimal(double num) {
        return cleanDecimal(jsToString(num));
    }

    /** formatNumber из buff.js: NaN → «0», ≥1e6 → «1.5M», ≥1e3 → «12.3K», иначе toString. */
    public static String formatNumber(double num) {
        if (num != num) return "0";
        if (num >= 1000000) return cleanDecimal(toFixed(num / 1000000, 2)) + "M";
        if (num >= 1000) return cleanDecimal(toFixed(num / 1000, 1)) + "K";
        return cleanDecimal(jsToString(num));
    }

    // ------------------------------------------------------------------ Math.round

    /** Math.round как в JS: ближайшее целое, ничья — к +∞; NaN/±∞ без изменений; (-0.5..0) даёт -0. */
    public static double jsRound(double x) {
        double f = Math.floor(x);
        double r = (x - f >= 0.5) ? f + 1 : f;
        if (r == 0 && x < 0) return -0.0;
        return r;
    }

    // ------------------------------------------------------------------ parseFloat / parseInt

    private static boolean isJsSpace(char c) {
        switch (c) {
            case 9: case 10: case 11: case 12: case 13: case 32:
            case 0xA0: case 0x1680: case 0x2028: case 0x2029: case 0x202F: case 0x205F: case 0x3000: case 0xFEFF:
                return true;
            default:
                return c >= 0x2000 && c <= 0x200A;
        }
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    /** JS parseFloat: ведущие пробелы пропускаются, берётся наибольший числовой префикс, иначе NaN. */
    public static double parseFloat(String s) {
        if (s == null) return Double.NaN;
        int n = s.length();
        int i = 0;
        while (i < n && isJsSpace(s.charAt(i))) i++;
        int start = i;
        boolean neg = false;
        if (i < n && (s.charAt(i) == '+' || s.charAt(i) == '-')) {
            neg = s.charAt(i) == '-';
            i++;
        }
        if (s.startsWith("Infinity", i)) return neg ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
        int intStart = i;
        while (i < n && isDigit(s.charAt(i))) i++;
        int intDigits = i - intStart;
        int fracDigits = 0;
        if (i < n && s.charAt(i) == '.') {
            int j = i + 1;
            while (j < n && isDigit(s.charAt(j))) j++;
            fracDigits = j - (i + 1);
            if (intDigits > 0 || fracDigits > 0) i = j; // «5.» допустимо, «.» — нет
        }
        if (intDigits == 0 && fracDigits == 0) return Double.NaN;
        if (i < n && (s.charAt(i) == 'e' || s.charAt(i) == 'E')) {
            int j = i + 1;
            if (j < n && (s.charAt(j) == '+' || s.charAt(j) == '-')) j++;
            int expStart = j;
            while (j < n && isDigit(s.charAt(j))) j++;
            if (j > expStart) i = j;
        }
        return Double.parseDouble(s.substring(start, i));
    }

    /** JS parseInt(s) без основания: «0x» — шестнадцатеричное, иначе десятичное; нет цифр → NaN. */
    public static double parseInt(String s) {
        if (s == null) return Double.NaN;
        int n = s.length();
        int i = 0;
        while (i < n && isJsSpace(s.charAt(i))) i++;
        boolean neg = false;
        if (i < n && (s.charAt(i) == '+' || s.charAt(i) == '-')) {
            neg = s.charAt(i) == '-';
            i++;
        }
        int radix = 10;
        if (i + 1 < n && s.charAt(i) == '0' && (s.charAt(i + 1) == 'x' || s.charAt(i + 1) == 'X')) {
            radix = 16;
            i += 2;
        }
        int start = i;
        while (i < n && Character.digit(s.charAt(i), radix) >= 0 && s.charAt(i) < 128) i++;
        if (i == start) return Double.NaN;
        String digits = s.substring(start, i);
        double v;
        if (radix == 10) v = Double.parseDouble(digits);
        else v = new BigInteger(digits, 16).doubleValue();
        return neg ? -v : v;
    }

    /** {@code parseFloat(s) || 0} */
    public static double num0(String s) {
        double v = parseFloat(s);
        return (v != v || v == 0) ? 0.0 : v;
    }

    /** {@code parseInt(s) || 0} */
    public static double int0(String s) {
        double v = parseInt(s);
        return (v != v || v == 0) ? 0.0 : v;
    }

    // ------------------------------------------------------------------ значение поля type="number"

    /**
     * Что вернёт {@code input.value} у поля type="number" в браузере для строки {@code raw}:
     * допустимое число (знак «-», цифры, «.», экспонента) остаётся как есть, иначе пустая строка.
     */
    public static String sanitizeNumberInput(String raw) {
        if (raw == null) return "";
        int n = raw.length();
        int i = 0;
        if (i < n && raw.charAt(i) == '-') i++;
        int intStart = i;
        while (i < n && isDigit(raw.charAt(i))) i++;
        int intDigits = i - intStart;
        if (i < n && raw.charAt(i) == '.') {
            int j = i + 1;
            int fs = j;
            while (j < n && isDigit(raw.charAt(j))) j++;
            if (j == fs) return "";
            i = j;
        } else if (intDigits == 0) {
            return "";
        }
        if (i < n && (raw.charAt(i) == 'e' || raw.charAt(i) == 'E')) {
            int j = i + 1;
            if (j < n && (raw.charAt(j) == '-' || raw.charAt(j) == '+')) j++;
            int es = j;
            while (j < n && isDigit(raw.charAt(j))) j++;
            if (j == es) return "";
            i = j;
        }
        if (i != n) return "";
        double v = Double.parseDouble(raw);
        if (Double.isInfinite(v) || v != v) return "";
        return raw;
    }

    /**
     * То, что получится в поле числа на русской клавиатуре/локали: единственная запятая считается
     * десятичной точкой, затем применяется {@link #sanitizeNumberInput(String)}.
     */
    public static String inputValue(String typed) {
        if (typed == null) return "";
        String t = typed;
        int c = t.indexOf(',');
        if (c != -1 && t.indexOf(',', c + 1) == -1 && t.indexOf('.') == -1) t = t.substring(0, c) + "." + t.substring(c + 1);
        return sanitizeNumberInput(t);
    }
}
