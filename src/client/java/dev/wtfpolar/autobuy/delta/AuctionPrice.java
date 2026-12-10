package dev.wtfpolar.autobuy.delta;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.regex.Pattern;

public final class AuctionPrice {
    private static final Pattern PRICE = Pattern.compile("(?iu)(?:ц[еe]н[аa]|стоимость|price)\\s*:?\\s*[$₽]?\\s*([0-9][0-9 .,\\u00a0]*)");
    private static final Pattern DOLLARS = Pattern.compile("\\$\\s*([0-9][0-9 .,\\u00a0]*)");
    private AuctionPrice() { }
    public static long parse(String line) {
        String clean = line.replaceAll("§.", "").toLowerCase(Locale.ROOT);
        var match = PRICE.matcher(clean);
        if (!match.find()) { match = DOLLARS.matcher(clean); if (!match.find()) return -1; }
        String amount = match.group(1).strip().replaceAll("[\\s\\u00a0]", "");
        int dot = Math.max(amount.lastIndexOf('.'), amount.lastIndexOf(','));
        if (dot >= 0 && amount.length()-dot-1 > 0 && amount.length()-dot-1 <= 2)
            amount = amount.substring(0,dot).replaceAll("[.,]", "") + "." + amount.substring(dot+1);
        else amount = amount.replaceAll("[.,]", "");
        try { long value = new BigDecimal(amount).setScale(0,RoundingMode.CEILING).longValueExact(); return value>0?value:-1; }
        catch (RuntimeException ignored) { return -1; }
    }
    public static boolean withinLimit(long total, int count, double unitLimit) {
        return total>0 && count>0 && Double.isFinite(unitLimit) && unitLimit>0 && total/(double)count<=unitLimit;
    }
    public static long discountedUnitPrice(double marketPrice,int discountPercent) {
        if(!Double.isFinite(marketPrice)||marketPrice<=0)return 0;
        int discount=Math.max(0,Math.min(100,discountPercent));
        return BigDecimal.valueOf(marketPrice).multiply(BigDecimal.valueOf(100-discount))
            .divide(BigDecimal.valueOf(100),0,RoundingMode.FLOOR).longValueExact();
    }
}
