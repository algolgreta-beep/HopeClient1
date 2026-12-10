package dev.wtfpolar.autobuy.delta;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

public final class AuctionBalance {
    private static final Pattern MONEY=Pattern.compile("(?iu)(?:монет(?:ы|а)?|баланс|balance|coins|money)\\s*[:»]?\\s*[$₽]?\\s*([0-9][0-9 .,\\u00a0]*)");
    private AuctionBalance() { }
    public static long parse(String line) {
        var match=MONEY.matcher(line.replaceAll("§.",""));
        if(!match.find())return -1;
        String amount=match.group(1).strip().replaceAll("[\\s\\u00a0]","");
        int separator=Math.max(amount.lastIndexOf('.'),amount.lastIndexOf(','));
        if(separator>=0&&amount.length()-separator-1>0&&amount.length()-separator-1<=2)
            amount=amount.substring(0,separator).replaceAll("[.,]","")+"."+amount.substring(separator+1);
        else amount=amount.replaceAll("[.,]","");
        try {return new BigDecimal(amount).setScale(0,RoundingMode.FLOOR).longValueExact();}
        catch(RuntimeException ignored) {return -1;}
    }
}
