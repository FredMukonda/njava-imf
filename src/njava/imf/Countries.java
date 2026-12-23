package njava.imf;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The IMF's codes for countries (ISO codes, plus a few of its own) and country groups, next to the names that people use. */
final class Countries {
    private Countries() {}

    private static final String COUNTRIES =
            "AFG:Afghanistan|ALB:Albania|DZA:Algeria|ASM:American Samoa|AND:Andorra|AGO:Angola|AIA:Anguilla|ATG:Antigua and Barbuda|" +
            "ARG:Argentina|ARM:Armenia|ABW:Aruba|AUS:Australia|AUT:Austria|AZE:Azerbaijan|BHS:Bahamas|BHR:Bahrain|BGD:Bangladesh|BRB:Barbados|" +
            "BLR:Belarus|BEL:Belgium|BLZ:Belize|BEN:Benin|BMU:Bermuda|BTN:Bhutan|BOL:Bolivia|BIH:Bosnia and Herzegovina|BWA:Botswana|" +
            "BRA:Brazil|VGB:British Virgin Islands|BRN:Brunei Darussalam|BGR:Bulgaria|BFA:Burkina Faso|BDI:Burundi|CPV:Cabo Verde|KHM:Cambodia|" +
            "CMR:Cameroon|CAN:Canada|CYM:Cayman Islands|CAF:Central African Republic|TCD:Chad|CHL:Chile|CHN:China|COL:Colombia|COM:Comoros|" +
            "COD:DR Congo|COG:Congo|COK:Cook Islands|CRI:Costa Rica|HRV:Croatia|CUB:Cuba|CUW:Curacao|CYP:Cyprus|CZE:Czech Republic|" +
            "CIV:Cote d'Ivoire|DNK:Denmark|DJI:Djibouti|DMA:Dominica|DOM:Dominican Republic|ECU:Ecuador|EGY:Egypt|SLV:El Salvador|" +
            "GNQ:Equatorial Guinea|ERI:Eritrea|EST:Estonia|SWZ:Eswatini|ETH:Ethiopia|FLK:Falkland Islands (Malvinas)|FRO:Faroe Islands|" +
            "FJI:Fiji|FIN:Finland|FRA:France|GUF:French Guiana|PYF:French Polynesia|GAB:Gabon|GMB:Gambia|GEO:Georgia|DEU:Germany|GHA:Ghana|" +
            "GIB:Gibraltar|GRC:Greece|GRL:Greenland|GRD:Grenada|GLP:Guadeloupe|GUM:Guam|GTM:Guatemala|GGY:Guernsey|GIN:Guinea|" +
            "GNB:Guinea-Bissau|GUY:Guyana|HTI:Haiti|VAT:Holy See|HND:Honduras|HKG:Hong Kong SAR|HUN:Hungary|ISL:Iceland|IND:India|" +
            "IDN:Indonesia|IRN:Iran|IRQ:Iraq|IRL:Ireland|IMN:Isle of Man|ISR:Israel|ITA:Italy|JAM:Jamaica|JPN:Japan|JEY:Jersey|JOR:Jordan|" +
            "KAZ:Kazakhstan|KEN:Kenya|KIR:Kiribati|PRK:North Korea|KOR:South Korea|KOS:Kosovo|KWT:Kuwait|KGZ:Kyrgyz Republic|" +
            "LAO:Lao People's Democratic Republic|LVA:Latvia|LBN:Lebanon|LSO:Lesotho|LBR:Liberia|LBY:Libya|LIE:Liechtenstein|LTU:Lithuania|" +
            "LUX:Luxembourg|MAC:Macao SAR|MDG:Madagascar|MWI:Malawi|MYS:Malaysia|MDV:Maldives|MLI:Mali|MLT:Malta|MHL:Marshall Islands|" +
            "MTQ:Martinique|MRT:Mauritania|MUS:Mauritius|MYT:Mayotte|MEX:Mexico|FSM:Micronesia|MDA:Moldova|MCO:Monaco|MNG:Mongolia|" +
            "MNE:Montenegro|MSR:Montserrat|MAR:Morocco|MOZ:Mozambique|MMR:Myanmar|NAM:Namibia|NRU:Nauru|NPL:Nepal|NLD:Netherlands|" +
            "NCL:New Caledonia|NZL:New Zealand|NIC:Nicaragua|NER:Niger|NGA:Nigeria|NIU:Niue|NFK:Norfolk Island|MKD:North Macedonia|" +
            "MNP:Northern Mariana Islands|NOR:Norway|OMN:Oman|PAK:Pakistan|PLW:Palau|PAN:Panama|PNG:Papua New Guinea|PRY:Paraguay|PER:Peru|" +
            "PHL:Philippines|PCN:Pitcairn Islands|POL:Poland|PRT:Portugal|PRI:Puerto Rico|QAT:Qatar|ROU:Romania|RUS:Russian Federation|" +
            "RWA:Rwanda|REU:Reunion|WSM:Samoa|SMR:San Marino|SAU:Saudi Arabia|SEN:Senegal|SRB:Serbia|SYC:Seychelles|SLE:Sierra Leone|" +
            "SGP:Singapore|SXM:Sint Maarten|SVK:Slovak Republic|SVN:Slovenia|SLB:Solomon Islands|SOM:Somalia|ZAF:South Africa|SSD:South Sudan|" +
            "ESP:Spain|LKA:Sri Lanka|SHN:St. Helena|KNA:St. Kitts and Nevis|LCA:St. Lucia|SPM:St. Pierre and Miquelon|" +
            "VCT:St. Vincent and the Grenadines|SDN:Sudan|SUR:Suriname|SJM:Svalbard and Jan Mayen Islands|SWE:Sweden|CHE:Switzerland|" +
            "SYR:Syrian Arab Republic|STP:Sao Tome and Principe|TWN:Taiwan Province of China|TJK:Tajikistan|TZA:Tanzania|THA:Thailand|" +
            "TLS:Timor-Leste|TGO:Togo|TKL:Tokelau|TON:Tonga|TTO:Trinidad and Tobago|TUN:Tunisia|TKM:Turkmenistan|TCA:Turks and Caicos Islands|" +
            "TUV:Tuvalu|TUR:Turkiye|UGA:Uganda|UKR:Ukraine|ARE:United Arab Emirates|GBR:United Kingdom|USA:United States|" +
            "VIR:United States Virgin Islands|URY:Uruguay|UZB:Uzbekistan|VUT:Vanuatu|VEN:Venezuela|VNM:Vietnam|WLF:Wallis and Futuna Islands|" +
            "WBG:West Bank and Gaza|YEM:Yemen|ZMB:Zambia|ZWE:Zimbabwe|ALA:Aland Islands|BES:Bonaire, Sint Eustatius and Saba|" +
            "ATF:French Southern Territories|CWX:Curacao and Sint Maarten|CSK:Czechoslovakia|DDR:German Democratic Republic|" +
            "ANT:Netherlands Antilles|VDR:Vietnam, Democratic Republic of|SCG:Serbia and Montenegro|SUN:Soviet Union|YAR:Yemen Arab Republic|" +
            "YMD:Yemen, People's Democratic Republic of|YUG:Yugoslavia|BLM:Saint Barthelemy|MAF:Saint Martin (French Part)|" +
            "SGS:South Georgia and the South Sandwich Islands|CXR:Christmas Island|CCK:Cocos Islands|ESH:Western Sahara|BVT:Bouvet Island|" +
            "IOT:British Indian Ocean Territory|HMD:Heard Island and McDonald Islands|UMI:United States Minor Outlying Islands|";

    private static final String GROUPS =
            "U019:Americas|U015:Northern Africa|U202:Sub-Saharan Africa|U002:Africa|U142:Asia|U053:Australia and New Zealand|U029:Caribbean|" +
            "U013:Central America|U143:Central Asia|U014:Eastern Africa|U030:Eastern Asia|U151:Eastern Europe|U150:Europe|U054:Melanesia|" +
            "U057:Micronesia|U017:Middle Africa|U154:Northern Europe|U009:Oceania|U061:Polynesia|U005:South America|U035:South-eastern Asia|" +
            "U018:Southern Africa|U034:Southern Asia|U039:Southern Europe|U011:Western Africa|U145:Western Asia|U155:Western Europe|" +
            "G202:Advanced Asia|G110:Advanced Economies|G906:Advanced Europe|G510:ASEAN-5|G940:Caucasus and Central Asia (CCA)|" +
            "G758:Central African Economic and Monetary Community (CEMAC)|G609:CFA franc zone|G619:East African Community (EAC)|" +
            "G309:Eastern Caribbean Currency Union (ECCU)|G776:Economic Community of West African States (ECOWAS)|" +
            "G209:EMDEs by External Financing: Net Creditors|G606:EMDEs by External Financing: Net Debtors|" +
            "G087:EMDEs by External Financing: Net Debtors with Arrears and/or Reschedulings|" +
            "G216:EMDEs by Source of Export Earnings: Diversified|G080:EMDEs by Source of Export Earnings: Fuel|" +
            "G083:EMDEs by Source of Export Earnings: Manufactures|G092:EMDEs by Source of Export Earnings: Nonfuel|" +
            "G089:EMDEs by Source of Export Earnings: Primary Products (excluding Fuel)|" +
            "G084:EMDEs by Source of Export Earnings: Services (including Income, Transfers)|G505:Emerging and Developing Asia|" +
            "G903:Emerging and Developing Europe|G1515:Emerging Asia|G200:Emerging Market and Developing Economies|" +
            "G1201:Emerging Market and Middle-Income Economies|G995:Euro Area (EA) - aggregate of member states|G998:European Union (EU)|" +
            "G715:Fragile and Conflict-affected States (FCS)|G120:G20|G119:G7|G450:Gulf Cooperation Council (GCC)|" +
            "G711:Heavily Indebted Poor Countries (HIPC)|G205:Latin America and the Caribbean (LAC)|" +
            "G201:Low-Income Developing Countries (LIDC)|G400:Middle East and Central Asia|G401:Middle East and Central Asia: Oil Exporters|" +
            "G402:Middle East and Central Asia: Oil Importers|G406:Middle East and North Africa (MENA)|G92031:North America|" +
            "G757:Southern African Customs Union (SACU)|G603:Sub-Saharan Africa|G1627:Sub-Saharan Africa (SSA): Low-Income|" +
            "G1626:Sub-Saharan Africa (SSA): Middle-Income|G1614:Sub-Saharan Africa (SSA): Oil Exporters|" +
            "G759:West African Economic and Monetary Union (WAEMU)|G001:World|G163:Euro Area|GASEAN:ASEAN|" +
            "G765:Southern African Development Community (SADC)|G760:Common Market for Eastern and Southern Africa (COMESA)|G129:Benelux|" +
            "GSAC:Southern African Customs Union (SACU)|AFR:Africa (AFR)|APD:Asia and Pacific (APD)|EUR:Europe (EUR)|" +
            "MCD:Middle East and Central Asia (MCD)|WHD:Western Hemisphere (WHD)|SDS:Small Developing States|GX123:Other Advanced Economies|";

    static final Map<String, String> NAME = new LinkedHashMap<>();
    private static final Map<String, String> BY_NAME = new HashMap<>();

    /** Groups written out as their members, so that every dataset has them. */
    static final Map<String, List<String>> MEMBERS = Map.of(
            "SADC", split("AGO BWA COM COD SWZ LSO MDG MWI MUS MOZ NAM SYC ZAF TZA ZMB ZWE"),
            "COMESA", split("BDI COM COD DJI EGY ERI SWZ ETH KEN LBY MDG MWI MUS RWA SYC SOM SDN TUN UGA ZMB ZWE"),
            "EAC", split("BDI COD KEN RWA SOM SSD TZA UGA"),
            "SACU", split("BWA SWZ LSO NAM ZAF"),
            "NEIGHBOURS", split("AGO BWA COD MWI MOZ NAM TZA ZWE"));

    static {
        for (String s : (COUNTRIES + GROUPS).split("\\|")) { String[] p = s.split(":", 2); NAME.put(p[0], p[1]); }
        String[] other = {"UK", "GBR", "Great Britain", "GBR", "Korea", "KOR", "Turkey", "TUR", "Czechia", "CZE", "Slovakia", "SVK", "Kyrgyzstan", "KGZ",
                "DRC", "COD", "Democratic Republic of the Congo", "COD", "Congo-Kinshasa", "COD", "Congo-Brazzaville", "COG", "Republic of the Congo", "COG",
                "Ivory Coast", "CIV", "Cape Verde", "CPV", "Swaziland", "SWZ", "Macedonia", "MKD", "Burma", "MMR", "Hong Kong", "HKG", "Macao", "MAC",
                "Taiwan", "TWN", "Laos", "LAO", "Syria", "SYR", "Russia", "RUS", "Palestine", "WBG", "PSE", "WBG", "XKX", "KOS", "XK", "KOS", "United States of America", "USA",
                "SSA", "G603", "Euro Area", "G163", "EU", "G998", "European Union", "G998", "EMDE", "G200", "Emerging and Developing Economies", "G200",
                "Emerging Markets", "G200", "Advanced", "G110", "LIDC", "G201", "Low-Income Countries", "G201", "ASEAN-5", "G510", "Latin America", "G205"};
        for (int i = 0; i < other.length; i += 2) name(other[i], other[i + 1]);
        for (int pass = 0; pass < 2; pass++) for (var e : NAME.entrySet()) {                 // the UN's regions (U...) last: the outlook has no data for them
            String c = e.getKey(), n = e.getValue();
            if ((c.startsWith("U") && c.length() > 3) != (pass == 1)) continue;
            name(n, c);
            if (n.contains(" (")) name(n.substring(0, n.indexOf(" (")), c);
        }
        for (String c : Locale.getISOCountries()) {
            Locale l = new Locale("", c);
            if (NAME.containsKey(l.getISO3Country())) { name(l.getDisplayCountry(Locale.ENGLISH), l.getISO3Country()); name(c, l.getISO3Country()); }
        }
    }
    private static List<String> split(String s) { return List.of(s.split(" ")); }
    private static void name(String n, String code) { BY_NAME.putIfAbsent(n.toLowerCase(Locale.ROOT), code); }

    /** The IMF's code for a code or a name; null when unknown. */
    static String find(String s) {
        String t = s.strip(), up = t.toUpperCase(Locale.ROOT);
        if (NAME.containsKey(up)) return up;
        String c = BY_NAME.get(t.toLowerCase(Locale.ROOT));
        return c != null ? c : t.matches("[GTU]X?[A-Z0-9_]*\\d[A-Z0-9_]*") ? t : null;        // a group that is not in the list above
    }

    static String name(String code) { return NAME.getOrDefault(code, code); }

    /** false for the world, regions and other groups. */
    static boolean isCountry(String code) { return code.length() == 3 && NAME.containsKey(code) && !List.of("AFR", "APD", "EUR", "MCD", "WHD", "SDS").contains(code); }
}
