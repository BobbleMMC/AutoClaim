package uz.akmalbek.autoclaim;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Decides which on-screen texts are safe claim, achievement, mail, or dismiss buttons. Pure Java. */
final class Matcher {
    enum Kind {
        CLAIM,
        ACHIEVEMENT,
        MAIL,
        DISMISS
    }

    static final class Item {
        final String text;
        final int left, top, right, bottom;

        Item(String text, int left, int top, int right, int bottom) {
            this.text = text;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }

        int x() { return (left + right) / 2; }

        int y() { return (top + bottom) / 2; }
    }

    static final class Result {
        final Item item;
        final Kind kind;
        final boolean accepted;
        final String reason;

        Result(Item item, Kind kind, boolean accepted, String reason) {
            this.item = item;
            this.kind = kind;
            this.accepted = accepted;
            this.reason = reason;
        }
    }

    private static final Pattern PRICE = Pattern.compile(
            "[$€£₽]\\s?\\d"
                    + "|\\d\\s?(?:[$€£₽]|(?:usd|eur|uzs|so'm|som|sum|rub)\\b)"
                    + "|\\b(?:usd|eur|uzs|so'm|som|sum|rub)\\s?\\d"
                    + "|\\b\\d+[.,]\\d{2}\\b");

    private final List<Pattern> keywords;
    private final List<Pattern> achievementKeywords;
    private final List<Pattern> mailKeywords;
    private final List<Pattern> dismissKeywords;
    private final List<Pattern> blocked;

    Matcher(String keywordCsv, String blockedCsv) {
        this(keywordCsv, "", "", "", blockedCsv);
    }

    Matcher(String keywordCsv, String achievementCsv, String blockedCsv) {
        this(keywordCsv, achievementCsv, "", "", blockedCsv);
    }

    Matcher(String keywordCsv, String achievementCsv, String mailCsv, String dismissCsv, String blockedCsv) {
        keywords = compile(keywordCsv);
        achievementKeywords = compile(achievementCsv);
        mailKeywords = compile(mailCsv);
        dismissKeywords = compile(dismissCsv);
        blocked = compile(blockedCsv);
    }

    private static List<Pattern> compile(String csv) {
        List<Pattern> out = new ArrayList<>();
        if (csv == null) return out;
        for (String word : csv.split(",")) {
            String w = normalize(word);
            if (!w.isEmpty()) {
                out.add(Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(w) + "(?![\\p{L}\\p{N}])"));
            }
        }
        return out;
    }

    static String normalize(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.ROOT).replace('’', '\'').replace('ʻ', '\'')
                .replace('‘', '\'').replace('`', '\'').trim();
    }

    private static boolean any(List<Pattern> patterns, String text) {
        for (Pattern p : patterns) {
            if (p.matcher(text).find()) return true;
        }
        return false;
    }

    private boolean isPrice(String text) {
        return PRICE.matcher(text).find();
    }

    private boolean isBlocked(String text) {
        return any(blocked, text);
    }

    private boolean isDanger(String text) {
        return isPrice(text) || isBlocked(text);
    }

    /** Evaluates all keyword-matching items with accept/reject reasons across all 4 kinds. */
    List<Result> diagnose(List<Item> screen) {
        List<Result> out = new ArrayList<>();
        if (screen == null) return out;
        for (Item item : screen) {
            String t = normalize(item.text);
            Kind kind;
            if (any(keywords, t)) {
                kind = Kind.CLAIM;
            } else if (any(achievementKeywords, t)) {
                kind = Kind.ACHIEVEMENT;
            } else if (any(mailKeywords, t)) {
                kind = Kind.MAIL;
            } else if (any(dismissKeywords, t)) {
                kind = Kind.DISMISS;
            } else {
                continue;
            }

            if (t.length() > 25) {
                out.add(new Result(item, kind, false, "too_long"));
            } else if (isPrice(t)) {
                out.add(new Result(item, kind, false, "price"));
            } else if (isBlocked(t)) {
                out.add(new Result(item, kind, false, "blocked"));
            } else if (hasDangerNearby(item, screen)) {
                out.add(new Result(item, kind, false, "danger_nearby"));
            } else {
                out.add(new Result(item, kind, true, "ok"));
            }
        }
        return out;
    }

    /** Accepted button-like texts matching a claim keyword. */
    List<Item> targets(List<Item> screen) {
        return targets(screen, Kind.CLAIM);
    }

    /** Accepted button-like texts of a specific kind. */
    List<Item> targets(List<Item> screen, Kind kind) {
        List<Item> out = new ArrayList<>();
        for (Result r : diagnose(screen)) {
            if (r.accepted && r.kind == kind) out.add(r.item);
        }
        return out;
    }

    private boolean hasDangerNearby(Item item, List<Item> screen) {
        int height = Math.max(1, item.bottom - item.top);
        int reachY = height * 3 / 2;
        int reachX = height * 3;
        for (Item other : screen) {
            if (other == item) continue;
            boolean sameColumn = other.left < item.right && other.right > item.left;
            boolean closeY = other.top < item.bottom + reachY && other.bottom > item.top - reachY;
            boolean sameRow = other.top < item.bottom && other.bottom > item.top;
            boolean closeX = other.left < item.right + reachX && other.right > item.left - reachX;
            if (((sameColumn && closeY) || (sameRow && closeX)) && isDanger(normalize(other.text))) {
                return true;
            }
        }
        return false;
    }
}
