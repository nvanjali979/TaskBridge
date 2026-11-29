package nl.taskbridge.shared.geo;

import java.util.Locale;
import java.util.regex.Pattern;

/** A Dutch postal address as entered by a user: postcode, house number and optional addition. */
public record DutchAddressQuery(String postcode, int houseNumber, String addition) {

    /** Four digits (not starting with 0) and two letters, optionally separated by a space. */
    private static final Pattern POSTCODE = Pattern.compile("^[1-9][0-9]{3}\\s?[A-Za-z]{2}$");

    public DutchAddressQuery {
        postcode = normalisePostcode(postcode);
        addition = addition == null || addition.isBlank() ? null : addition.trim().toUpperCase(Locale.ROOT);
    }

    public static boolean isValidPostcode(String postcode) {
        return postcode != null && POSTCODE.matcher(postcode.trim()).matches();
    }

    /** "1012 rj" becomes "1012RJ". */
    public static String normalisePostcode(String postcode) {
        return postcode == null ? null : postcode.replaceAll("\\s", "").toUpperCase(Locale.ROOT);
    }
}
