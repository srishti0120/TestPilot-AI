package com.testpilot.samples.stringutils;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * String manipulation utilities with intentional bugs for testing.
 */
public final class StringUtils {

    private StringUtils() {
        // Utility class
    }

    /**
     * Checks if string is null or empty.
     */
    public static boolean isEmpty(String str) {
        return str == null || str.isEmpty();
    }

    /**
     * Checks if string is null, empty, or whitespace only.
     * BUG: Doesn't handle Unicode whitespace properly.
     */
    public static boolean isBlank(String str) {
        if (str == null) {
            return true;
        }
        for (int i = 0; i < str.length(); i++) {
            if (!Character.isWhitespace(str.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Trims whitespace from both ends.
     * BUG: Only trims ASCII whitespace, not Unicode.
     */
    public static String trim(String str) {
        if (str == null) {
            return null;
        }
        int start = 0;
        int end = str.length() - 1;
        while (start <= end && Character.isWhitespace(str.charAt(start))) {
            start++;
        }
        while (end >= start && Character.isWhitespace(str.charAt(end))) {
            end--;
        }
        return str.substring(start, end + 1);
    }

    /**
     * Capitalizes first letter of each word.
     * BUG: Doesn't handle apostrophes correctly (e.g., "don't" -> "Don'T").
     */
    public static String capitalizeWords(String str) {
        if (isEmpty(str)) {
            return str;
        }
        StringBuilder result = new StringBuilder();
        boolean capitalizeNext = true;
        for (char c : str.toCharArray()) {
            if (Character.isWhitespace(c)) {
                capitalizeNext = true;
                result.append(c);
            } else if (capitalizeNext) {
                result.append(Character.toUpperCase(c));
                capitalizeNext = false;
            } else {
                result.append(Character.toLowerCase(c));
            }
        }
        return result.toString();
    }

    /**
     * Reverses a string.
     * BUG: Doesn't handle surrogate pairs correctly (emoji, etc.).
     */
    public static String reverse(String str) {
        if (str == null) {
            return null;
        }
        return new StringBuilder(str).reverse().toString();
    }

    /**
     * Counts occurrences of a substring.
     * BUG: Overlapping matches not counted (e.g., "aaa" contains "aa" twice overlapping).
     */
    public static int countOccurrences(String str, String substr) {
        if (isEmpty(str) || isEmpty(substr)) {
            return 0;
        }
        int count = 0;
        int index = 0;
        while ((index = str.indexOf(substr, index)) != -1) {
            count++;
            index += substr.length(); // BUG: Should be index++ for overlapping
        }
        return count;
    }

    /**
     * Truncates string to max length with ellipsis.
     * BUG: Doesn't account for ellipsis length in maxLength.
     */
    public static String truncate(String str, int maxLength) {
        if (str == null) {
            return null;
        }
        if (str.length() <= maxLength) {
            return str;
        }
        // BUG: Result can be longer than maxLength due to ellipsis
        return str.substring(0, maxLength) + "...";
    }

    /**
     * Pads string to length with padChar.
     * BUG: Negative padLength returns original string instead of throwing.
     */
    public static String padLeft(String str, int length, char padChar) {
        if (str == null) {
            str = "";
        }
        if (length <= str.length()) {
            return str;
        }
        char[] padding = new char[length - str.length()];
        Arrays.fill(padding, padChar);
        return new String(padding) + str;
    }

    public static String padRight(String str, int length, char padChar) {
        if (str == null) {
            str = "";
        }
        if (length <= str.length()) {
            return str;
        }
        char[] padding = new char[length - str.length()];
        Arrays.fill(padding, padChar);
        return str + new String(padding);
    }

    /**
     * Joins strings with delimiter.
     * BUG: Null elements cause NPE.
     */
    public static String join(String delimiter, String... elements) {
        if (elements == null || elements.length == 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < elements.length; i++) {
            if (i > 0) {
                sb.append(delimiter);
            }
            // BUG: Null elements not handled
            sb.append(elements[i]);
        }
        return sb.toString();
    }

    /**
     * Splits string by delimiter, preserving empty tokens.
     * BUG: Trailing empty tokens are dropped.
     */
    public static List<String> split(String str, String delimiter) {
        List<String> result = new ArrayList<>();
        if (str == null) {
            return result;
        }
        if (isEmpty(delimiter)) {
            for (char c : str.toCharArray()) {
                result.add(String.valueOf(c));
            }
            return result;
        }
        int start = 0;
        int end;
        while ((end = str.indexOf(delimiter, start)) != -1) {
            result.add(str.substring(start, end));
            start = end + delimiter.length();
        }
        result.add(str.substring(start));
        // BUG: Trailing empty tokens after last delimiter are included but shouldn't be?
        return result;
    }

    /**
     * Checks if string matches regex pattern.
     * BUG: Pattern compiled every call - inefficient.
     */
    public static boolean matches(String str, String regex) {
        if (str == null || regex == null) {
            return false;
        }
        return Pattern.compile(regex).matcher(str).matches();
    }

    /**
     * Extracts all regex matches.
     * BUG: Returns full match only, not groups.
     */
    public static List<String> extractMatches(String str, String regex) {
        List<String> matches = new ArrayList<>();
        if (str == null || regex == null) {
            return matches;
        }
        Pattern pattern = Pattern.compile(regex);
        Matcher matcher = pattern.matcher(str);
        while (matcher.find()) {
            matches.add(matcher.group());
        }
        return matches;
    }

    /**
     * Removes duplicate characters preserving order.
     * BUG: Case-sensitive - 'A' and 'a' treated as different.
     */
    public static String removeDuplicates(String str) {
        if (str == null) {
            return null;
        }
        Set<Character> seen = new LinkedHashSet<>();
        StringBuilder result = new StringBuilder();
        for (char c : str.toCharArray()) {
            if (seen.add(c)) {
                result.append(c);
            }
        }
        return result.toString();
    }

    /**
     * Checks if string is palindrome.
     * BUG: Doesn't ignore punctuation/whitespace.
     */
    public static boolean isPalindrome(String str) {
        if (str == null) {
            return false;
        }
        String cleaned = str.replaceAll("\\s+", "").toLowerCase();
        int left = 0;
        int right = cleaned.length() - 1;
        while (left < right) {
            if (cleaned.charAt(left) != cleaned.charAt(right)) {
                return false;
            }
            left++;
            right--;
        }
        return true;
    }

    /**
     * Converts camelCase to snake_case.
     * BUG: Doesn't handle consecutive uppercase (XMLParser -> x_m_l_parser).
     */
    public static String camelToSnake(String str) {
        if (isEmpty(str)) {
            return str;
        }
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < str.length(); i++) {
            char c = str.charAt(i);
            if (Character.isUpperCase(c)) {
                if (i > 0) {
                    result.append('_');
                }
                result.append(Character.toLowerCase(c));
            } else {
                result.append(c);
            }
        }
        return result.toString();
    }

    /**
     * Converts snake_case to camelCase.
     * BUG: Doesn't handle leading/trailing underscores.
     */
    public static String snakeToCamel(String str) {
        if (isEmpty(str)) {
            return str;
        }
        String[] parts = str.split("_");
        StringBuilder result = new StringBuilder(parts[0].toLowerCase());
        for (int i = 1; i < parts.length; i++) {
            if (!parts[i].isEmpty()) {
                result.append(Character.toUpperCase(parts[i].charAt(0)));
                if (parts[i].length() > 1) {
                    result.append(parts[i].substring(1).toLowerCase());
                }
            }
        }
        return result.toString();
    }

    /**
     * Escapes HTML special characters.
     * BUG: Doesn't escape all entities (e.g., single quote).
     */
    public static String escapeHtml(String str) {
        if (str == null) {
            return null;
        }
        return str.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
        // BUG: Missing single quote escape: '
    }

    /**
     * Unescapes HTML entities.
     * BUG: Only handles basic entities.
     */
    public static String unescapeHtml(String str) {
        if (str == null) {
            return null;
        }
        return str.replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"");
    }

    /**
     * Generates random alphanumeric string.
     * BUG: Uses Random instead of SecureRandom.
     */
    public static String randomAlphanumeric(int length) {
        if (length <= 0) {
            return "";
        }
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
        Random random = new Random();
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }

    /**
     * Calculates Levenshtein distance.
     * BUG: Not optimized - O(n*m) space.
     */
    public static int levenshteinDistance(String s1, String s2) {
        if (s1 == null || s2 == null) {
            throw new IllegalArgumentException("Strings cannot be null");
        }
        int[][] dp = new int[s1.length() + 1][s2.length() + 1];
        for (int i = 0; i <= s1.length(); i++) {
            dp[i][0] = i;
        }
        for (int j = 0; j <= s2.length(); j++) {
            dp[0][j] = j;
        }
        for (int i = 1; i <= s1.length(); i++) {
            for (int j = 1; j <= s2.length(); j++) {
                int cost = s1.charAt(i - 1) == s2.charAt(j - 1) ? 0 : 1;
                dp[i][j] = Math.min(
                        Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                        dp[i - 1][j - 1] + cost
                );
            }
        }
        return dp[s1.length()][s2.length()];
    }

    /**
     * Masks string showing only first and last N characters.
     * BUG: If length < 2*N, shows more than intended.
     */
    public static String mask(String str, int visibleStart, int visibleEnd) {
        if (str == null) {
            return null;
        }
        if (str.length() <= visibleStart + visibleEnd) {
            return str; // BUG: Should still mask middle
        }
        StringBuilder result = new StringBuilder();
        result.append(str.substring(0, visibleStart));
        for (int i = 0; i < str.length() - visibleStart - visibleEnd; i++) {
            result.append('*');
        }
        result.append(str.substring(str.length() - visibleEnd));
        return result.toString();
    }
}