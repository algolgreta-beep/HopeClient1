package dev.wtfpolar.autobuy.delta;
final class EntryText {
 private static final String[] NUMBERS={"I","II","III","IV","V","VI","VII","VIII","IX","X"};
 static String roman(int amplifier) {return amplifier>=0 && amplifier<10?NUMBERS[amplifier]:Integer.toString(amplifier+1);}
 static int roman(String text) {for(int i=0;i<10;i++)if(NUMBERS[i].equalsIgnoreCase(text))return i+1;try{return Integer.parseInt(text);}catch(Exception ignored){return 0;}}
}
