package njava.imf;

import njava.Out;
import njava.Plot;
import org.knowm.xchart.XYChart;
import org.knowm.xchart.style.Styler;
import tech.tablesaw.api.DateColumn;
import tech.tablesaw.api.DoubleColumn;
import tech.tablesaw.api.StringColumn;
import tech.tablesaw.api.Table;
import tech.tablesaw.columns.Column;

import java.awt.Color;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.util.*;
import java.util.function.Function;

/**
 * IMF data, read straight from the web service of the IMF's data portal (api.imf.org, free, no key) into tables.
 * <pre>
 *   Table t = IMF.get("Zambia, Malawi, Kenya", "growth inflation public_debt", "2000", "2027");   // yearly
 *   Table m = IMF.get("ZMB ZAF", "inflation exchange_rate", "M", "2015", "today");                // or "Q"
 *   IMF.plot(t, "growth");                        // one line per country
 *   IMF.indicators();                             // the ready-made indicators
 *
 *   IMF.outlook("Zambia", "growth");              // how the IMF's forecast changed between its reports
 *   IMF.commodity("copper cobalt oil", "M", "2000", "");
 *   IMF.partners("Zambia", "exports");            // main trade partners
 *
 *   IMF.search("interest rate");                  // find any IMF dataset
 *   IMF.info("MFS_IR", "ZMB");                    // its dimensions, and what it has for a country
 *   IMF.codes("MFS_IR", "INDICATOR", "lending");  // the codes of one dimension
 *   Table q = IMF.query("MFS_IR", "COUNTRY=ZMB+MWI INDICATOR=MFS162_RT_PT_A_PT FREQUENCY=M", "2010", "");
 * </pre>
 * Countries are ISO codes (ZMB or ZM), names separated by commas ("Zambia, DR Congo"), "neighbours" (Zambia's eight neighbours),
 * SADC, COMESA, EAC or SACU (their members), IMF groups ("World", "Sub-Saharan Africa", "Advanced Economies" ...) or "all".
 * Dates are "2000", "2000Q1", "2000-01", "today" or "" (no limit).
 * <p>
 * Answers are kept for a day (lists of datasets and codes for a month) in ~/.njava/imf; {@link #refresh()} empties it.
 * This package is not endorsed by the IMF. When you publish results, cite the IMF dataset.
 */
public final class IMF {
    private IMF() {}

    private static final String BASE = "https://api.imf.org/external/sdmx/3.0/", OLD = "https://api.imf.org/external/sdmx/2.1/";
    private static final Duration DATA_AGE = Duration.ofDays(1), LIST_AGE = Duration.ofDays(30);
    private static final String CSV = "application/vnd.sdmx.data+csv;version=2.0.0", OLD_CSV = "application/vnd.sdmx.data+csv;version=1.0.0", JSON = "application/json";
    private static final String UA = "Mozilla/5.0 (compatible; NJava-IMF/1.0)";
    private static final int MAX_SERIES = 6000;                                    // whole datasets can be 500 MB
    private static final Set<String> FORECASTS = Set.of("WEO", "AFRREO", "FM");

    private static boolean quiet = false, verbose = false, lastStale = false;
    private static HttpClient http;
    private static Function<String, String> downloader = null;
    private static List<Flow> flowList;
    private static final Map<String, Structure> STRUCTURES = new HashMap<>();
    private static final Map<String, String> TITLES = new HashMap<>();            // column or table -> chart title

    // ------------------------------------------------------------------ settings

    /** Turns the printed reports off (true) or back on (false, the default). */
    public static void quiet(boolean q) { quiet = q; }

    /** true prints every address that is downloaded. */
    public static void verbose(boolean v) { verbose = v; }

    /** The folder where downloaded answers are kept. */
    public static Path cacheDir() { return Path.of(System.getProperty("user.home"), ".njava", "imf"); }

    /** Empties the cache, so the next calls fetch fresh data. */
    public static void refresh() {
        try (var s = Files.list(cacheDir())) {
            s.forEach(p -> { try { Files.deleteIfExists(p); } catch (IOException ignored) { } });
        } catch (IOException ignored) { }
        flowList = null; STRUCTURES.clear();
        if (!quiet) System.out.println("IMF cache emptied: " + cacheDir());
    }

    /** Replaces the downloader (address to text) by your own function, e.g. saved answers for tests; null goes back to the internet. */
    public static void downloader(Function<String, String> f) { downloader = f; flowList = null; STRUCTURES.clear(); }

    // ------------------------------------------------------------------ ready-made indicators

    private record Source(String dataset, String key, String freqs, double divide, String description, String unit) {}
    private static final Map<String, List<Source>> INDICATORS = new LinkedHashMap<>();

    /**
     * Adds a ready-made indicator of your own for {@link #get}. key is the IMF key of the dataset with {c} where the countries go and
     * {f} where the frequency goes; frequencies lists the ones it has, e.g. "MQA"; values are divided by divide (1 leaves them alone).
     * A second call with the same name and other frequencies adds those.
     */
    public static void define(String name, String dataset, String key, String frequencies, double divide, String description, String unit) {
        if (!key.contains("{c}")) throw new IllegalArgumentException("The key needs {c} where the countries go, e.g. \"{c}.NGDP_RPCH.{f}\".");
        String f = frequencies.toUpperCase(Locale.ROOT);
        List<Source> l = INDICATORS.computeIfAbsent(name.toLowerCase(Locale.ROOT), k -> new ArrayList<>());
        l.removeIf(s -> s.freqs.chars().anyMatch(c -> f.indexOf(c) >= 0));
        l.add(new Source(dataset, key, f, divide, description, unit));
    }

    static { Indicators.register(); }

    private static String freqs(List<Source> l) {
        StringBuilder b = new StringBuilder();
        for (String f : new String[]{"M", "Q", "A"}) for (Source s : l) if (s.freqs.contains(f)) b.append(b.isEmpty() ? "" : " ").append(f);
        return b.toString();
    }

    /** Prints the ready-made indicators that {@link #get} knows by name. */
    public static void indicators() {
        List<String[]> r = new ArrayList<>();
        INDICATORS.forEach((n, l) -> r.add(new String[]{n, freqs(l), l.get(0).description + ", " + l.get(0).unit}));
        StringBuilder o = new StringBuilder(Out.title("IMF ready-made indicators")).append('\n');
        o.append(Out.block(new String[]{"name", "freq", "what it is"}, r.toArray(new String[0][]), new boolean[3], 1));
        o.append(Out.reading("Use them in IMF.get(\"Zambia, Malawi\", \"growth inflation\", \"2000\", \"today\") for years, or "
                + "IMF.get(\"ZMB MWI\", \"inflation\", \"M\", \"2015\", \"today\") for months. Anything else: IMF.search(\"words\") and IMF.query.")).append('\n').append(Out.end());
        Out.print(o);
    }

    /** The ready-made indicators as a table: name, freq, description, unit, dataset, key. */
    public static Table indicatorTable() {
        StringColumn[] c = cols("name", "freq", "description", "unit", "dataset", "key");
        INDICATORS.forEach((n, l) -> { for (Source x : l) {
            String[] v = {n, x.freqs, x.description, x.unit, x.dataset, x.key};
            for (int j = 0; j < v.length; j++) c[j].append(v[j]);
        } });
        return Table.create("IMF indicators", c);
    }

    /** Yearly ready-made indicators, the whole history (and the IMF's projections). */
    public static Table get(String countries, String indicators) { return get(countries, indicators, "A", "", ""); }

    /** Yearly ready-made indicators; see {@link #get(String, String, String, String, String)}. */
    public static Table get(String countries, String indicators, String start, String end) { return get(countries, indicators, "A", start, end); }

    /**
     * Ready-made indicators for some countries as one long table: country, iso3, period, date, time (decimal year), then one
     * column per indicator. frequency is "M", "Q" or "A". Indicators can be renamed: "infl=inflation g=growth".
     * The table suits Data.col, Ols and Var after {@link #country}, and panels after {@link #complete}.
     */
    public static Table get(String countries, String indicators, String frequency, String start, String end) {
        String f = frequency == null || frequency.isBlank() ? "" : frequency.strip().substring(0, 1).toUpperCase(Locale.ROOT);
        if (!f.matches("[MQA]")) throw new IllegalArgumentException("frequency must be \"M\" (monthly), \"Q\" (quarterly) or \"A\" (annual).");
        checkDates(start, end);
        List<String> names = new ArrayList<>(), asIs = new ArrayList<>();
        List<Source> spec = new ArrayList<>();
        for (String p : (indicators == null ? "" : indicators).strip().split("[\\s,;]+")) {
            if (p.isEmpty()) continue;
            int eq = p.indexOf('=');
            String what = (eq < 0 ? p : p.substring(eq + 1)).toLowerCase(Locale.ROOT), as = eq < 0 ? what : p.substring(0, eq);
            List<Source> l = INDICATORS.get(what);
            if (l == null) throw new IllegalArgumentException("No ready-made indicator called \"" + what + "\". IMF.indicators() lists them; "
                    + "IMF.search(\"words\") finds any other IMF dataset for IMF.query.");
            Source s = null;
            for (Source x : l) if (x.freqs.contains(f)) s = x;
            if (s == null) throw new IllegalArgumentException("The IMF has \"" + what + "\" at frequency " + freqs(l).replace(" ", " or ") + ", not " + f + ".");
            if (names.contains(as)) throw new IllegalArgumentException("Two columns would be called " + as + ". Rename one, e.g. \"x=" + what + "\".");
            names.add(as); asIs.add(what); spec.add(s);
        }
        if (spec.isEmpty()) throw new IllegalArgumentException("Name at least one indicator, e.g. \"growth\". IMF.indicators() lists them.");
        List<String> asked = countryCodes(countries);
        String cc = asked.isEmpty() ? "*" : String.join("+", asked);

        TreeMap<String, Object[]> rows = new TreeMap<>();
        boolean stale = false;
        List<String> notes = new ArrayList<>();
        int n = spec.size();
        for (int k = 0; k < n; k++) {
            Source x = spec.get(k);
            Csv d = fetchData(flowRef(x.dataset), x.key.replace("{c}", cc).replace("{f}", f), start, end);
            stale |= lastStale;
            TITLES.put(names.get(k), x.description + (x.unit.isEmpty() ? "" : " (" + x.unit + ")"));
            if (d.rows.isEmpty()) { notes.add("The IMF has no " + asIs.get(k) + " for these countries and dates (column left NaN)."); continue; }
            int area = d.col("COUNTRY"), per = d.col("TIME_PERIOD"), val = d.col("OBS_VALUE");
            Set<String> have = new HashSet<>();
            for (String[] r : d.rows) {
                double v = number(r[val]);
                if (Double.isNaN(v)) continue;
                String iso = r[area], label = Countries.name(iso);
                have.add(iso);
                Object[] row = rows.computeIfAbsent(label + "\0" + iso + "\0" + r[per], z -> {
                    Object[] a = new Object[3 + n]; Arrays.fill(a, 3, 3 + n, Double.NaN); return a; });
                row[0] = label; row[1] = iso; row[2] = r[per];
                row[3 + k] = v / x.divide;
            }
            List<String> miss = new ArrayList<>(asked);
            miss.removeAll(have);
            if (!miss.isEmpty()) notes.add("No " + asIs.get(k) + " for: " + cut(String.join(", ", miss), 60) + ".");
        }
        if (rows.isEmpty()) throw new IllegalArgumentException("The IMF has no " + String.join(", ", asIs) + " for " + countries + " at these dates.");
        Table t = longTable("IMF", rows.values(), names);
        if (!quiet) Out.print(getReport(t, names, spec, f, notes, stale));
        return t;
    }

    /** rows of country, iso3, period and one value per column, in order. */
    private static Table longTable(String name, Collection<Object[]> rows, List<String> columns) {
        StringColumn[] s = cols("country", "iso3", "period");
        DateColumn dc = DateColumn.create("date");
        DoubleColumn tc = DoubleColumn.create("time");
        DoubleColumn[] v = new DoubleColumn[columns.size()];
        for (int k = 0; k < v.length; k++) v[k] = DoubleColumn.create(columns.get(k));
        for (Object[] r : rows) {
            for (int j = 0; j < 3; j++) s[j].append((String) r[j]);
            LocalDate d = periodDate((String) r[2]);
            dc.append(d); tc.append(decYear(d));
            for (int k = 0; k < v.length; k++) v[k].append((Double) r[3 + k]);
        }
        Table t = Table.create(name, s);
        t.addColumns(dc, tc);
        t.addColumns(v);
        return t;
    }

    private static String getReport(Table t, List<String> names, List<Source> spec, String f, List<String> notes, boolean stale) {
        LinkedHashSet<String> who = new LinkedHashSet<>(t.stringColumn("country").asList());
        StringBuilder o = new StringBuilder(Out.title("IMF data")).append('\n');
        o.append(Out.kv("countries", who.size() <= 6 ? String.join(", ", who) : who.size() + " countries and groups")).append('\n');
        o.append(Out.kv("frequency", f.equals("M") ? "monthly" : f.equals("Q") ? "quarterly" : "annual", "rows", String.valueOf(t.rowCount()))).append('\n');
        o.append(Out.kv("source", "IMF data portal (api.imf.org)")).append('\n').append(Out.section("Indicators")).append('\n');
        String[][] r = new String[names.size()][];
        boolean ahead = false;
        for (int k = 0; k < r.length; k++) {
            Source x = spec.get(k);
            int obs = 0; String a = null, b = null;
            for (int i = 0; i < t.rowCount(); i++) if (!Double.isNaN(t.doubleColumn(names.get(k)).getDouble(i))) {
                String p = t.stringColumn("period").get(i); obs++;
                if (a == null || p.compareTo(a) < 0) a = p;
                if (b == null || p.compareTo(b) > 0) b = p;
            }
            ahead |= FORECASTS.contains(x.dataset) && b != null && Integer.parseInt(b.substring(0, 4)) >= LocalDate.now().getYear();
            r[k] = new String[]{names.get(k), cut(x.description, 38), cut(x.unit, 22), x.dataset, String.valueOf(obs), a == null ? "-" : a + " to " + b};
        }
        o.append(Out.block(new String[]{"column", "description", "unit", "dataset", "obs", "periods"}, r, new boolean[]{false, false, false, false, true, false}, 1));
        if (ahead) o.append(Out.reading("Outlook figures for " + LocalDate.now().getYear() + " and later are IMF projections; for some countries the year or two before are estimates too. "
                + "IMF.between(t, \"\", \"" + (LocalDate.now().getYear() - 1) + "\") leaves the projections out.")).append('\n');
        for (String s : notes) o.append(Out.reading(s)).append('\n');
        if (stale) o.append(staleNote());
        return o.append(Out.end()).toString();
    }

    // ------------------------------------------------------------------ the outlook and its earlier editions

    /**
     * How the IMF's figures and projections changed: a World Economic Outlook indicator of one country in the latest edition and in the
     * earlier editions that the IMF keeps online. The table is long (period, date, time, edition, value), so
     * IMF.plot(t, "value") draws one line per edition and IMF.wide(t, "edition") puts them side by side.
     */
    public static Table outlook(String country, String indicator) { return outlook(country, indicator, String.valueOf(LocalDate.now().getYear() - 6), ""); }

    /** {@link #outlook(String, String)} between two years. */
    public static Table outlook(String country, String indicator, String start, String end) {
        checkDates(start, end);
        String c = one(country), what = indicator.strip().toLowerCase(Locale.ROOT);
        Source x = null;
        for (Source s : INDICATORS.getOrDefault(what, List.of())) if (s.dataset.equals("WEO")) x = s;
        if (x == null) {
            StringJoiner j = new StringJoiner(", ");
            INDICATORS.forEach((n, l) -> { if (l.stream().anyMatch(s -> s.dataset.equals("WEO"))) j.add(n); });
            throw new IllegalArgumentException("\"" + indicator + "\" is not a World Economic Outlook indicator. Choose from: " + j + ".");
        }
        TreeMap<String, String> editions = new TreeMap<>();                          // 2025-10 -> dataset
        for (Flow f : flows()) if (f.id.matches("WEO_\\d{4}_[A-Z]+_VINTAGE")) editions.put(f.id.substring(4, 8) + "-" + month(f.id.substring(9, 12)), f.id);
        editions.put("latest", "WEO");
        String key = x.key.replace("{c}", c).replace("{f}", "A");
        StringColumn[] s = cols("period", "edition");
        DateColumn dc = DateColumn.create("date");
        DoubleColumn tc = DoubleColumn.create("time"), v = DoubleColumn.create("value");
        boolean stale = false;
        for (var e : editions.entrySet()) {
            Csv d = fetchData(flowRef(e.getValue()), key, start, end);
            stale |= lastStale;
            if (d.rows.isEmpty()) continue;
            int per = d.col("TIME_PERIOD"), val = d.col("OBS_VALUE");
            for (String[] r : d.rows) {
                if (Double.isNaN(number(r[val]))) continue;
                LocalDate day = periodDate(r[per]);
                s[0].append(r[per]); s[1].append(e.getKey()); dc.append(day); tc.append(decYear(day)); v.append(number(r[val]) / x.divide);
            }
        }
        String who = Countries.name(c);
        if (v.isEmpty()) throw new IllegalArgumentException("The World Economic Outlook has no " + what + " for " + who + " at these dates.");
        Table t = Table.create(who + " " + what, s[0], dc, tc, s[1], v);
        TITLES.put(t.name(), who + ": " + x.description + " (" + x.unit + ")");
        if (!quiet) {
            Table w = wide(t, "edition");
            List<String> cn = w.columnNames().subList(3, w.columnCount());
            String[] head = new String[cn.size() + 1];
            boolean[] right = new boolean[head.length];
            head[0] = "year";
            for (int j = 1; j < head.length; j++) { head[j] = cn.get(j - 1); right[j] = true; }
            String[][] r = new String[w.rowCount()][head.length];
            for (int i = 0; i < r.length; i++) {
                r[i][0] = w.stringColumn("period").get(i);
                for (int j = 1; j < head.length; j++) { double y = w.doubleColumn(cn.get(j - 1)).getDouble(i); r[i][j] = Double.isNaN(y) ? "" : String.format(Locale.ROOT, "%.2f", y); }
            }
            StringBuilder o = new StringBuilder(Out.title("IMF World Economic Outlook, " + who)).append('\n');
            o.append(Out.kv("indicator", x.description + ", " + x.unit)).append('\n').append(Out.section("Editions of the outlook")).append('\n');
            o.append(Out.block(head, r, right, 1));
            String last = lastActual(key);
            if (!last.isEmpty()) o.append(Out.reading("In the latest edition the last year that is not an estimate or projection is " + last + ".")).append('\n');
            if (stale) o.append(staleNote());
            Out.print(o.append(Out.end()));
        }
        return t;
    }

    private static String month(String m) {
        int i = List.of("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC").indexOf(m);
        return String.format("%02d", i + 1);
    }

    /** The outlook's own note of the last year with actual data; "" when it has none (only the older service sends it). */
    private static String lastActual(String key) {
        try {
            String y = String.valueOf(LocalDate.now().getYear());
            Csv d = parseCsv(fetch(OLD + "data/WEO/" + key + "?startPeriod=" + y + "&endPeriod=" + y, OLD_CSV, DATA_AGE));
            return d.rows.isEmpty() ? "" : d.rows.get(0)[d.col("LATEST_ACTUAL_ANNUAL_DATA")];
        } catch (RuntimeException e) { return ""; }
    }

    // ------------------------------------------------------------------ commodity prices

    /** Prints the commodities that {@link #commodity} knows by name. */
    public static void commodities() {
        StringBuilder o = new StringBuilder(Out.title("IMF commodity prices")).append('\n');
        o.append(Out.block(new String[]{"name", "code", "unit"}, Indicators.COMMODITIES, new boolean[3], 1));
        o.append(Out.reading("Use them in IMF.commodity(\"copper oil\", \"M\", \"2000\", \"\"). Any other code of the dataset works too: "
                + "IMF.codes(\"PCPS\", \"INDICATOR\") lists them.")).append('\n');
        Out.print(o.append(Out.end()));
    }

    /**
     * World market prices from the IMF's Primary Commodity Prices: columns period, date, time, then one per commodity. names are from
     * {@link #commodities()} or are IMF codes such as PCOPP, and can be renamed ("cu=copper"). frequency is "M", "Q" or "A".
     */
    public static Table commodity(String names, String frequency, String start, String end) {
        String f = frequency == null || frequency.isBlank() ? "" : frequency.strip().substring(0, 1).toUpperCase(Locale.ROOT);
        if (!f.matches("[MQA]")) throw new IllegalArgumentException("frequency must be \"M\" (monthly), \"Q\" (quarterly) or \"A\" (annual).");
        checkDates(start, end);
        Map<String, String> as = new LinkedHashMap<>(), unit = new HashMap<>();              // column -> code, code -> unit
        for (String p : names.strip().split("[\\s,;]+")) {
            int eq = p.indexOf('=');
            String what = eq < 0 ? p : p.substring(eq + 1), code = null;
            for (String[] c : Indicators.COMMODITIES) if (c[0].equalsIgnoreCase(what) || c[1].equalsIgnoreCase(what)) { code = c[1]; unit.put(code, c[2]); }
            if (code == null && what.matches("P[A-Z0-9]{3,}")) code = what;
            if (code == null) throw new IllegalArgumentException("No commodity called \"" + what + "\". IMF.commodities() lists them.");
            as.put(eq < 0 ? what : p.substring(0, eq), code);
        }
        Csv d = fetchData(flowRef("PCPS"), "G001." + String.join("+", new LinkedHashSet<>(as.values())) + ".USD+INDEX." + f, start, end);
        boolean stale = lastStale;
        Map<String, Map<String, Double>> usd = new HashMap<>(), index = new HashMap<>();
        TreeSet<String> periods = new TreeSet<>();
        if (!d.rows.isEmpty()) {
            int ind = d.col("INDICATOR"), tr = d.col("DATA_TRANSFORMATION"), per = d.col("TIME_PERIOD"), val = d.col("OBS_VALUE");
            for (String[] r : d.rows) if (!Double.isNaN(number(r[val])))
                (r[tr].equals("USD") ? usd : index).computeIfAbsent(r[ind], k -> new HashMap<>()).put(r[per], number(r[val]));
        }
        List<DoubleColumn> cols = new ArrayList<>();
        List<String[]> rep = new ArrayList<>();
        for (String code : as.values()) periods.addAll(usd.getOrDefault(code, index.getOrDefault(code, Map.of())).keySet());
        for (var e : as.entrySet()) {
            boolean price = usd.containsKey(e.getValue());
            Map<String, Double> m = price ? usd.get(e.getValue()) : index.get(e.getValue());
            if (m == null) throw new IllegalArgumentException("The IMF has no price of " + e.getKey() + " (" + e.getValue() + ") at these dates.");
            DoubleColumn c = DoubleColumn.create(e.getKey());
            for (String p : periods) { Double y = m.get(p); c.append(y == null ? Double.NaN : y); }
            cols.add(c);
            String u = price ? unit.getOrDefault(e.getValue(), "US$") : "index, 2016 = 100";
            TITLES.put(e.getKey(), Character.toUpperCase(e.getKey().charAt(0)) + e.getKey().substring(1).replace('_', ' ') + " (" + u + ")");
            TreeSet<String> own = new TreeSet<>(m.keySet());
            rep.add(new String[]{e.getKey(), e.getValue(), u, String.valueOf(own.size()), own.first() + " to " + own.last()});
        }
        StringColumn pc = StringColumn.create("period");
        DateColumn dc = DateColumn.create("date");
        DoubleColumn tc = DoubleColumn.create("time");
        for (String p : periods) { LocalDate x = periodDate(p); pc.append(p); dc.append(x); tc.append(decYear(x)); }
        Table t = Table.create("IMF commodity prices", pc, dc, tc);
        cols.forEach(t::addColumns);
        if (!quiet) {
            StringBuilder o = new StringBuilder(Out.title("IMF commodity prices")).append('\n');
            o.append(Out.block(new String[]{"column", "code", "unit", "obs", "periods"}, rep.toArray(new String[0][]), new boolean[]{false, false, false, true, false}, 1));
            if (stale) o.append(staleNote());
            Out.print(o.append(Out.end()));
        }
        return t;
    }

    // ------------------------------------------------------------------ trade by partner

    private static String flowCode(String flow) {
        String f = flow == null ? "" : flow.strip().toLowerCase(Locale.ROOT);
        if (f.startsWith("ex")) return "XG_FOB_USD";
        if (f.startsWith("im")) return "MG_CIF_USD";
        throw new IllegalArgumentException("flow must be \"exports\" or \"imports\".");
    }

    /** The 15 main partners of a country in goods trade, in the latest year; see {@link #partners(String, String, int, int)}. */
    public static Table partners(String country, String flow) { return partners(country, flow, 0, 15); }

    /**
     * The main partners of a country in goods trade, printed and returned: rank, partner, iso3, value (US$ million), share (%).
     * flow is "exports" or "imports"; year 0 means the latest; top is the number of partners.
     */
    public static Table partners(String country, String flow, int year, int top) {
        String c = one(country), f = flowCode(flow), what = f.startsWith("X") ? "exports" : "imports", who = Countries.name(c), ref = flowRef("IMTS");
        int y = year;
        if (y <= 0) {
            Csv w = fetchData(ref, c + "." + f + ".G001.A", "", "");
            for (String[] r : w.rows) if (!Double.isNaN(number(r[w.col("OBS_VALUE")]))) y = Math.max(y, Integer.parseInt(r[w.col("TIME_PERIOD")].substring(0, 4)));
            if (y <= 0) throw new IllegalArgumentException("The IMF has no " + what + " of " + who + ".");
        }
        Csv d = fetchData(ref, c + "." + f + ".*.A", "" + y, "" + y);
        if (d.rows.isEmpty()) throw new IllegalArgumentException("The IMF has no " + what + " of " + who + " in " + y + ".");
        int to = d.col("COUNTERPART_COUNTRY"), val = d.col("OBS_VALUE");
        double total = Double.NaN;
        List<String[]> rows = new ArrayList<>();
        for (String[] r : d.rows) {
            if (r[to].equals("G001")) total = number(r[val]);
            else if (Countries.isCountry(r[to]) && number(r[val]) > 0) rows.add(r);
        }
        rows.sort(Comparator.comparingDouble((String[] r) -> -number(r[val])));
        if (rows.size() > top) rows = rows.subList(0, Math.max(1, top));
        DoubleColumn rank = DoubleColumn.create("rank"), v = DoubleColumn.create("value"), s = DoubleColumn.create("share");
        StringColumn[] n = cols("partner", "iso3");
        String[][] p = new String[rows.size()][];
        double sum = 0;
        for (int i = 0; i < p.length; i++) {
            String[] r = rows.get(i);
            double x = number(r[val]), q = 100 * x / total;
            sum += q;
            rank.append(i + 1); n[0].append(Countries.name(r[to])); n[1].append(r[to]); v.append(x / 1e6); s.append(q);
            p[i] = new String[]{"" + (i + 1), cut(n[0].get(i), 40), r[to], String.format(Locale.ROOT, "%.1f", x / 1e6), String.format(Locale.ROOT, "%.1f", q)};
        }
        Table t = Table.create(who + " " + what + " " + y, rank, n[0], n[1], v, s);
        if (!quiet) {
            StringBuilder o = new StringBuilder(Out.title(who + ", " + what + " of goods by partner, " + y)).append('\n');
            o.append(Out.kv("total", String.format(Locale.ROOT, "%.1f", total / 1e6) + " US$ million", "source", "IMF, trade in goods by partner")).append('\n');
            o.append(Out.block(new String[]{"rank", "partner", "iso3", "US$ million", "share %"}, p, new boolean[]{true, false, false, true, true}, 1));
            o.append(Out.reading("These " + p.length + " make up " + String.format(Locale.ROOT, "%.1f", sum) + "% of the " + what + ".")).append('\n');
            if (lastStale) o.append(staleNote());
            Out.print(o.append(Out.end()));
        }
        return t;
    }

    /** Yearly goods trade of one country with some partners; see {@link #trade(String, String, String, String, String, String)}. */
    public static Table trade(String country, String partners, String flow, String start, String end) { return trade(country, partners, flow, "A", start, end); }

    /**
     * Goods trade of one country with some partners in US$ million, "M", "Q" or "A". country and iso3 are the partner, then period,
     * date, time and exports (or imports), so plot, wide, country and between work on it. "World" is the total.
     */
    public static Table trade(String country, String partners, String flow, String frequency, String start, String end) {
        String f = frequency == null || frequency.isBlank() ? "" : frequency.strip().substring(0, 1).toUpperCase(Locale.ROOT);
        if (!f.matches("[MQA]")) throw new IllegalArgumentException("frequency must be \"M\" (monthly), \"Q\" (quarterly) or \"A\" (annual).");
        checkDates(start, end);
        String c = one(country), fc = flowCode(flow), what = fc.startsWith("X") ? "exports" : "imports", who = Countries.name(c);
        List<String> to = countryCodes(partners);
        Csv d = fetchData(flowRef("IMTS"), c + "." + fc + "." + (to.isEmpty() ? "*" : String.join("+", to)) + "." + f, start, end);
        TreeMap<String, Object[]> rows = new TreeMap<>();
        if (!d.rows.isEmpty()) {
            int cp = d.col("COUNTERPART_COUNTRY"), per = d.col("TIME_PERIOD"), val = d.col("OBS_VALUE");
            for (String[] r : d.rows) if (!Double.isNaN(number(r[val])))
                rows.put(Countries.name(r[cp]) + "\0" + r[cp] + "\0" + r[per], new Object[]{Countries.name(r[cp]), r[cp], r[per], number(r[val]) / 1e6});
        }
        if (rows.isEmpty()) throw new IllegalArgumentException("The IMF has no " + what + " of " + who + " with " + partners + " at these dates.");
        Table t = longTable(who + " " + what, rows.values(), List.of(what));
        TITLES.put(what, who + ": goods " + what + " by partner (US$ million)");
        if (!quiet) {
            StringBuilder o = new StringBuilder(Out.title(who + ", " + what + " of goods, US$ million")).append('\n');
            o.append(Out.kv("rows", String.valueOf(t.rowCount()), "periods", minMax(t.stringColumn("period")))).append('\n');
            o.append(Out.kv("partners", cut(String.join(", ", new LinkedHashSet<>(t.stringColumn("country").asList())), 60))).append('\n');
            if (lastStale) o.append(staleNote());
            Out.print(o.append(Out.end()));
        }
        return t;
    }

    // ------------------------------------------------------------------ any dataset

    /** Everything a dataset has for a filter, all dates; see {@link #query(String, String, String, String)}. */
    public static Table query(String dataset, String filter) { return query(dataset, filter, "", ""); }

    /**
     * Any IMF dataset. dataset is a code from {@link #search}, such as "CPI". filter names codes by dimension,
     * "COUNTRY=ZMB+MWI FREQUENCY=M INDICATOR=..." (a dimension left out means all its codes), or is an IMF key such as
     * "ZMB+MWI.CPI._T.IX.M". The table has one column per dimension, then period, date, time (decimal year) and value.
     */
    public static Table query(String dataset, String filter, String start, String end) {
        checkDates(start, end);
        String flow = flowRef(dataset);
        Structure s = structure(flow);
        String key = keyFrom(flow, s, filter);
        int series = available(flow, key).series;
        if (series == 0) throw new IllegalArgumentException("The IMF has no data for this selection (" + id(flow) + ", key " + key
                + "). IMF.info(\"" + id(flow) + "\", \"country\") shows what it has for a country.");
        if (series > MAX_SERIES) throw new IllegalArgumentException("That is " + series + " series, too many for one download (the limit is " + MAX_SERIES
                + "). Name codes for more dimensions, e.g. COUNTRY=ZMB.");
        Csv d = fetchData(flow, key, start, end);
        boolean stale = lastStale;
        if (d.rows.isEmpty()) throw new IllegalArgumentException("The IMF has this series, but not at these dates.");
        int per = d.col("TIME_PERIOD"), val = d.col("OBS_VALUE");
        StringColumn[] sc = new StringColumn[s.dims.size()];
        List<String> fixed = new ArrayList<>(), vary = new ArrayList<>();
        for (int j = 0; j < sc.length; j++) {
            int c = d.col(s.dims.get(j).id);
            sc[j] = StringColumn.create(d.head[c]);
            for (String[] r : d.rows) sc[j].append(r[c]);
            if (sc[j].countUnique() == 1) fixed.add(d.head[c]); else vary.add(d.head[c]);
        }
        StringColumn pc = StringColumn.create("period");
        DateColumn dc = DateColumn.create("date");
        DoubleColumn tc = DoubleColumn.create("time"), vc = DoubleColumn.create("value");
        for (String[] r : d.rows) {
            LocalDate x = periodDate(r[per]);
            pc.append(r[per]); dc.append(x); tc.append(decYear(x)); vc.append(number(r[val]));
        }
        Table t = Table.create(id(flow), sc);
        t.addColumns(pc, dc, tc, vc);
        List<String> order = new ArrayList<>(vary);
        order.add("date");
        t = t.sortAscendingOn(order.toArray(new String[0]));
        t.setName(id(flow));
        TITLES.put(t.name(), fixed.contains("INDICATOR") ? dim(s, "INDICATOR", flow).codes.getOrDefault(t.stringColumn("INDICATOR").get(0), s.title) : s.title);
        if (!quiet) Out.print(queryReport(t, s, flow, fixed, vary, stale));
        return t;
    }

    private static String queryReport(Table t, Structure s, String flow, List<String> fixed, List<String> vary, boolean stale) {
        StringBuilder o = new StringBuilder(Out.title("IMF " + id(flow))).append('\n');
        o.append(Out.kv("dataset", s.title)).append('\n');
        o.append(Out.kv("rows", String.valueOf(t.rowCount()), "periods", minMax(t.stringColumn("period")))).append('\n');
        if (!vary.isEmpty()) {
            o.append(Out.section("Dimensions with several codes")).append('\n');
            String[][] r = new String[vary.size()][];
            for (int i = 0; i < r.length; i++) {
                List<String> u = new ArrayList<>(new LinkedHashSet<>(t.stringColumn(vary.get(i)).asList()));
                r[i] = new String[]{vary.get(i), String.valueOf(u.size()), cut(String.join(" ", u), 46)};
            }
            o.append(Out.block(new String[]{"dimension", "codes", "which"}, r, new boolean[]{false, true, false}, 1));
        }
        if (!fixed.isEmpty() && t.rowCount() > 0) {
            o.append(Out.section("The same in every row")).append('\n');
            String[][] r = new String[fixed.size()][];
            for (int i = 0; i < r.length; i++) {
                String c = t.stringColumn(fixed.get(i)).get(0);
                r[i] = new String[]{fixed.get(i), c, cut(dim(s, fixed.get(i), flow).codes.getOrDefault(c, ""), 48)};
            }
            o.append(Out.block(new String[]{"dimension", "code", "meaning"}, r, new boolean[3], 1));
        }
        o.append(Out.reading("Amounts of money are in single units, not millions.")).append('\n');
        if (vary.size() == 1) o.append(Out.reading("IMF.wide(t, \"" + vary.get(0) + "\") gives one column per code; IMF.plot(t, \"value\") draws them.")).append('\n');
        else if (vary.size() > 1) o.append(Out.reading("Several dimensions vary. Name codes for all but one of them to get one series per code.")).append('\n');
        if (stale) o.append(staleNote());
        return o.append(Out.end()).toString();
    }

    /** What a code of a dataset means, e.g. IMF.label("CPI", "COICOP_1999", "CP01"); the code itself when unknown. */
    public static String label(String dataset, String dimension, String code) {
        String flow = flowRef(dataset);
        return dim(structure(flow), dimension, flow).codes.getOrDefault(code, code);
    }

    // ------------------------------------------------------------------ finding datasets and codes

    private record Flow(String agency, String id, String version, String name) {
        boolean vintage() { return id.endsWith("_VINTAGE"); }
    }
    private record Dim(String id, String name, Map<String, String> codes) {}
    private record Structure(String title, List<Dim> dims) {}
    private record Available(int series, String from, String to, Map<String, Set<String>> codes) {}

    /** Every IMF dataset as a table: dataset, name, agency, version. Names ending in _VINTAGE are earlier editions. */
    public static Table datasets() {
        StringColumn[] c = cols("dataset", "name", "agency", "version");
        for (Flow f : flows()) { c[0].append(f.id); c[1].append(f.name); c[2].append(f.agency); c[3].append(f.version); }
        return Table.create("IMF datasets", c);
    }

    /** Prints the datasets whose code or name has every word, e.g. IMF.search("interest rate"). Add "vintage" to see earlier editions; "" lists all. */
    public static void search(String words) {
        String[] ws = words.toLowerCase(Locale.ROOT).strip().split("\\s+");
        boolean old = words.toLowerCase(Locale.ROOT).contains("vintage");
        List<Flow> hit = new ArrayList<>();
        for (Flow f : flows()) {
            String hay = (f.id + " " + f.name).toLowerCase(Locale.ROOT);
            if (f.vintage() == old && Arrays.stream(ws).allMatch(hay::contains)) hit.add(f);
        }
        hit.sort(Comparator.comparing(Flow::id));
        StringBuilder o = new StringBuilder(Out.title(words.isBlank() ? "IMF datasets" : "IMF datasets matching \"" + words.strip() + "\"")).append('\n');
        if (hit.isEmpty()) o.append(Out.reading("Nothing found. Try fewer or shorter words, e.g. \"price\", or IMF.search(\"\") for the whole list. "
                + "Indicators inside a dataset are found with IMF.codes(\"WEO\", \"INDICATOR\", \"debt\").")).append('\n');
        else {
            String[][] r = new String[hit.size()][];
            for (int i = 0; i < r.length; i++) r[i] = new String[]{hit.get(i).id, cut(hit.get(i).name, 66)};
            o.append(Out.block(new String[]{"dataset", "name"}, r, new boolean[2], 1));
            o.append(Out.reading("IMF.info(\"" + hit.get(0).id + "\") shows a dataset's dimensions.")).append('\n');
        }
        Out.print(o.append(Out.end()));
    }

    /** Prints a dataset's dimensions, in the order of its key, with some of the codes that have data. */
    public static void info(String dataset) { info(dataset, "all"); }

    /** The same for some countries only, e.g. IMF.info("MFS_IR", "Zambia"): what the dataset has for them, and for which years. */
    public static void info(String dataset, String countries) {
        String flow = flowRef(dataset);
        Structure s = structure(flow);
        List<String> cc = countryCodes(countries);
        String key = cc.isEmpty() ? "" : keyFrom(flow, s, "COUNTRY=" + String.join("+", cc));
        Available a = available(flow, key);
        StringBuilder o = new StringBuilder(Out.title("IMF " + id(flow))).append('\n');
        o.append(Out.kv("dataset", s.title)).append('\n');
        if (!cc.isEmpty()) {
            StringJoiner j = new StringJoiner(", ");
            for (String c : cc) j.add(Countries.name(c));
            o.append(Out.kv("countries", cut(j.toString(), 60))).append('\n');
        }
        o.append(Out.kv("series", String.valueOf(a.series), "years", a.series == 0 ? "-" : a.from + " to " + a.to)).append('\n');
        if (a.series == 0) o.append(Out.reading("The IMF has nothing here for " + countries + ".")).append('\n');
        else {
            o.append(Out.section("Dimensions")).append('\n');
            String[][] r = new String[s.dims.size()][];
            for (int i = 0; i < r.length; i++) {
                Dim d = s.dims.get(i);
                Set<String> u = a.codes.getOrDefault(d.id, d.codes.keySet());
                r[i] = new String[]{d.id, cut(d.name, 24), String.valueOf(u.size()), cut(String.join(" ", u), 36)};
            }
            o.append(Out.block(new String[]{"dimension", "name", "codes", "such as"}, r, new boolean[]{false, false, true, false}, 1));
            o.append(Out.reading("IMF.codes(\"" + id(flow) + "\", \"" + s.dims.get(Math.min(1, s.dims.size() - 1)).id + "\""
                    + (cc.isEmpty() ? "" : ", \"\", \"" + cut(String.join(" ", cc), 30) + "\"") + ") explains the codes of one dimension.")).append('\n');
        }
        Out.print(o.append(Out.end()));
    }

    /** Prints the codes of one dimension of a dataset and what they mean. */
    public static void codes(String dataset, String dimension) { codes(dataset, dimension, ""); }

    /** Prints the codes of one dimension whose code or meaning has every word, e.g. IMF.codes("BOP", "INDICATOR", "direct investment"). */
    public static void codes(String dataset, String dimension, String text) { codes(dataset, dimension, text, "all"); }

    /** The same, but only the codes that have data for some countries, e.g. IMF.codes("MFS_IR", "INDICATOR", "", "Zambia"). */
    public static void codes(String dataset, String dimension, String text, String countries) {
        Table t = codeTable(dataset, dimension, countries);
        String[] q = text.strip().toLowerCase(Locale.ROOT).split("\\s+");
        List<String[]> r = new ArrayList<>();
        for (int i = 0; i < t.rowCount(); i++) {
            String c = t.stringColumn("code").get(i), m = t.stringColumn("meaning").get(i), hay = (c + " " + m).toLowerCase(Locale.ROOT);
            if (Arrays.stream(q).allMatch(hay::contains)) r.add(new String[]{c, cut(m, 90)});
        }
        int show = Math.min(80, r.size());
        StringBuilder o = new StringBuilder(Out.title("IMF " + t.name())).append('\n');
        if (show > 0) o.append(Out.block(new String[]{"code", "meaning"}, r.subList(0, show).toArray(new String[0][]), new boolean[2], 1));
        o.append(Out.reading(show == 0 ? "No code matches." : show < r.size() ? "Showing " + show + " of " + r.size()
                + ". Add a word as third argument to narrow it; IMF.codeTable gives them all." : show + (show == 1 ? " code." : " codes."))).append('\n');
        Out.print(o.append(Out.end()));
    }

    /** The codes of one dimension that have data, as a table: code, meaning. */
    public static Table codeTable(String dataset, String dimension) { return codeTable(dataset, dimension, "all"); }

    /** The codes of one dimension that have data for some countries, as a table: code, meaning. */
    public static Table codeTable(String dataset, String dimension, String countries) {
        String flow = flowRef(dataset);
        Structure s = structure(flow);
        Dim d = dim(s, dimension, flow);
        List<String> cc = countryCodes(countries);
        Available a = available(flow, cc.isEmpty() ? "" : keyFrom(flow, s, "COUNTRY=" + String.join("+", cc)));
        Set<String> used = a.series == 0 ? Set.of() : a.codes.get(d.id);
        StringColumn[] c = cols("code", "meaning");
        d.codes.forEach((k, v) -> { if (used == null || used.contains(k)) { c[0].append(k); c[1].append(v); } });
        return Table.create(id(flow) + " " + d.id, c);
    }

    private static Dim dim(Structure s, String name, String flow) {
        List<String> ids = new ArrayList<>();
        for (Dim d : s.dims) { if (d.id.equalsIgnoreCase(name.strip())) return d; ids.add(d.id); }
        throw new IllegalArgumentException(id(flow) + " has no dimension " + name.strip() + ". Its dimensions: " + String.join(", ", ids) + ".");
    }

    /** The key of a filter: codes joined by "+" for each dimension in order, "*" for a dimension left out. */
    private static String keyFrom(String flow, Structure s, String filter) {
        String f = filter == null ? "" : filter.strip();
        Map<String, String> want = new HashMap<>();
        if (f.isEmpty() || f.equalsIgnoreCase("all")) f = "";
        else if (!f.contains("=")) {
            String[] p = f.split("\\.", -1);
            if (p.length > s.dims.size()) throw new IllegalArgumentException("The key " + f + " has " + p.length + " parts, but " + id(flow) + " has " + s.dims.size() + " dimensions.");
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < p.length; i++) if (!p[i].isBlank() && !p[i].equals("*")) b.append(s.dims.get(i).id).append('=').append(p[i]).append(' ');
            f = b.toString().strip();
        }
        if (!f.isEmpty()) for (String p : f.split("[\\s;]+")) {
            int eq = p.indexOf('=');
            if (eq < 1) throw new IllegalArgumentException("Write the filter as DIMENSION=CODE pairs separated by spaces, e.g. \"COUNTRY=ZMB+MWI FREQUENCY=M\" (\"" + p + "\" is not one).");
            Dim d = dim(s, p.substring(0, eq), flow);
            StringJoiner v = new StringJoiner("+");
            for (String c : p.substring(eq + 1).split("[+,]")) {
                if (c.isEmpty()) continue;
                if (!d.codes.isEmpty() && !d.codes.containsKey(c)) throw new IllegalArgumentException(d.id + " has no code " + c
                        + " in this dataset. IMF.codes(\"" + id(flow) + "\", \"" + d.id + "\") lists them.");
                v.add(c);
            }
            want.put(d.id, v.toString());
        }
        StringJoiner k = new StringJoiner(".");
        for (Dim d : s.dims) { String v = want.getOrDefault(d.id, ""); k.add(v.isEmpty() ? "*" : v); }
        return k.toString();
    }

    private static List<Flow> flows() {
        if (flowList != null) return flowList;
        List<Flow> out = new ArrayList<>();
        for (Object o : list(map(map(Json.parse(fetch(BASE + "structure/dataflow/all/*/+", JSON, LIST_AGE))).get("data")).get("dataflows"))) {
            Map<String, Object> m = map(o);
            out.add(new Flow(str(m.get("agencyID")), str(m.get("id")), str(m.get("version")), name(m).strip()));
        }
        out.sort(Comparator.comparing(Flow::id));
        return flowList = out;
    }

    /** "IMF.STA/CPI" for "CPI". */
    private static String flowRef(String dataset) {
        String d = dataset.strip();
        int cut = Math.max(d.lastIndexOf(':'), Math.max(d.lastIndexOf('/'), d.lastIndexOf(',')));
        String id = d.substring(cut + 1).replaceAll("\\(.*$", "");                    // IMF.STA:CPI(5.0.0), as the portal writes it
        for (Flow f : flows()) if (f.id.equalsIgnoreCase(id)) return f.agency + "/" + f.id;
        throw new IllegalArgumentException("No IMF dataset called " + d + ". Find it with IMF.search(\"words\").");
    }

    private static Structure structure(String flow) {
        Structure had = STRUCTURES.get(flow);
        if (had != null) return had;
        Map<String, Object> data = map(map(Json.parse(fetch(BASE + "structure/dataflow/" + flow + "/+?references=descendants", JSON, LIST_AGE))).get("data"));
        String title = id(flow);
        for (Object o : list(data.get("dataflows"))) if (str(map(o).get("id")).equals(id(flow))) title = name(map(o)).strip();
        Map<String, Map<String, String>> lists = new HashMap<>();
        for (Object o : list(data.get("codelists"))) {
            Map<String, String> codes = new LinkedHashMap<>();
            for (Object c : list(map(o).get("codes"))) codes.put(str(map(c).get("id")), name(map(c)));
            lists.put(str(map(o).get("agencyID")) + ":" + str(map(o).get("id")), codes);
        }
        Map<String, Map<String, Object>> concepts = new HashMap<>();                  // "SCHEME.CONCEPT"
        for (Object o : list(data.get("conceptSchemes"))) for (Object c : list(map(o).get("concepts")))
            concepts.put(str(map(o).get("agencyID")) + ":" + str(map(o).get("id")) + "." + str(map(c).get("id")), map(c));
        if (list(data.get("dataStructures")).isEmpty()) throw new IllegalStateException("The IMF sent no description of " + id(flow) + ".");
        List<Dim> dims = new ArrayList<>();
        for (Object o : list(map(map(map(list(data.get("dataStructures")).get(0)).get("dataStructureComponents")).get("dimensionList")).get("dimensions"))) {
            String id = str(map(o).get("id"));
            if (id.equals("TIME_PERIOD")) continue;
            Map<String, Object> concept = concepts.getOrDefault(urn(str(map(o).get("conceptIdentity"))), Map.of());
            String en = str(map(map(o).get("localRepresentation")).get("enumeration"));
            if (en.isEmpty()) en = str(map(concept.get("coreRepresentation")).get("enumeration"));
            String label = name(concept);
            dims.add(new Dim(id, label.isEmpty() ? id : label, lists.getOrDefault(urn(en), Map.of())));
        }
        Structure s = new Structure(title, dims);
        STRUCTURES.put(flow, s);
        return s;
    }

    /** "IMF:CL_X" of "urn:...Codelist=IMF:CL_X(1.0+.0)" and "IMF:CS_X.Y" of "urn:...Concept=IMF:CS_X(1.0).Y". */
    private static String urn(String u) { return u.replaceAll("^.*=", "").replaceAll("\\([^)]*\\)", ""); }

    /** How many series a key has, from when to when, and with which codes. */
    private static Available available(String flow, String key) {
        String body = fetch(BASE + "availability/dataflow/" + flow + "/+/" + (key.isEmpty() ? "*" : key) + "/all", JSON, DATA_AGE);
        List<Object> all = list(map(map(Json.parse(body)).get("data")).get("dataConstraints"));
        if (all.isEmpty()) return new Available(0, "", "", Map.of());
        Map<String, Object> m = map(all.get(0));
        int n = 0; String a = "", b = "";
        for (Object o : list(m.get("annotations"))) {
            String t = str(map(o).get("title"));
            switch (str(map(o).get("id"))) {
                case "series_count" -> n = (int) number(t);
                case "time_period_start" -> a = t.substring(0, Math.min(4, t.length()));
                case "time_period_end" -> b = t.length() < 10 ? t : lastYear(t);
                default -> { }
            }
        }
        Map<String, Set<String>> codes = new HashMap<>();
        for (Object r : list(m.get("cubeRegions"))) for (Object kv : list(map(r).get("components"))) {
            Set<String> s = codes.computeIfAbsent(str(map(kv).get("id")), z -> new LinkedHashSet<>());
            for (Object v : list(map(kv).get("values"))) s.add(v instanceof Map ? str(map(v).get("value")) : str(v));
        }
        codes.values().removeIf(Set::isEmpty);
        return new Available(n, a, b, codes);
    }

    /** The service gives the first day after the last period: 2026-01-01 when data end in 2025. */
    private static String lastYear(String day) { return String.valueOf(LocalDate.parse(day.substring(0, 10)).minusDays(1).getYear()); }

    // ------------------------------------------------------------------ working with the tables

    /** The rows of one country (ISO code or name) of a table from {@link #get} or {@link #query(String, String, String, String)}. */
    public static Table country(Table t, String country) {
        String c = one(country);
        StringColumn iso = t.stringColumn(t.containsColumn("iso3") ? "iso3" : "COUNTRY");
        Table out = t.where(iso.isEqualTo(c));
        if (out.rowCount() == 0) throw new IllegalArgumentException("No rows for " + country + " in this table. It has: "
                + String.join(", ", new LinkedHashSet<>(iso.asList())) + ".");
        return out;
    }

    /**
     * One column per code, on the union of the dates: columns period, date, time, then the codes. For a table from
     * {@link #get}, column is an indicator and there is one column per country (ISO code, or name for a group); for a table from query, column is
     * the dimension to spread, e.g. "COUNTRY".
     */
    public static Table wide(Table t, String column) {
        boolean fromGet = t.containsColumn("iso3");
        if (!t.containsColumn(column)) throw new IllegalArgumentException("The table has no column " + column + ". It has: " + String.join(", ", t.columnNames()) + ".");
        String by = fromGet ? "iso3" : column, val = fromGet ? column : "value";
        if (!fromGet) for (Column<?> c : t.columns()) if (c instanceof StringColumn s && !s.name().equals(by) && !s.name().equals("period") && s.countUnique() > 1)
            throw new IllegalArgumentException("The table also has several codes of " + s.name() + ". Name one of them in the filter of IMF.query first.");
        StringColumn g = t.stringColumn(by), p = t.stringColumn("period");
        DateColumn d = t.dateColumn("date");
        DoubleColumn v = t.doubleColumn(val);
        TreeMap<LocalDate, String> dates = new TreeMap<>();
        Map<String, Map<LocalDate, Double>> m = new LinkedHashMap<>();
        for (int i = 0; i < t.rowCount(); i++) {
            dates.put(d.get(i), p.get(i));
            Double had = m.computeIfAbsent(fromGet && !Countries.isCountry(g.get(i)) ? t.stringColumn("country").get(i) : g.get(i), k -> new HashMap<>()).put(d.get(i), v.getDouble(i));
            if (had != null) throw new IllegalArgumentException("More than one value for " + g.get(i) + " at " + p.get(i) + ": the table mixes frequencies or series.");
        }
        StringColumn pc = StringColumn.create("period");
        DateColumn dc = DateColumn.create("date");
        DoubleColumn tc = DoubleColumn.create("time");
        dates.forEach((k, x) -> { pc.append(x); dc.append(k); tc.append(decYear(k)); });
        Table out = Table.create(val.equals("value") ? t.name() : val, pc, dc, tc);
        m.forEach((k, s) -> {
            DoubleColumn c = DoubleColumn.create(k);
            for (LocalDate x : dates.keySet()) { Double y = s.get(x); c.append(y == null ? Double.NaN : y); }
            out.addColumns(c);
        });
        return out;
    }

    /** One line per country (or per combination of codes that varies) for one value column; shown in the Plots pane. */
    public static XYChart plot(Table t, String column) {
        XYChart c = Plot.small(cut(column.equals("value") ? TITLES.getOrDefault(t.name(), t.name()) : TITLES.getOrDefault(column, column), 70), "", "");
        c.getStyler().setXAxisDecimalPattern("0");
        List<StringColumn> by = new ArrayList<>();
        if (t.containsColumn("country")) by.add(t.stringColumn("country"));
        else for (Column<?> x : t.columns()) if (x instanceof StringColumn s && !s.name().equals("period") && s.countUnique() > 1) by.add(s);
        DoubleColumn tm = t.doubleColumn("time"), v = t.doubleColumn(column);
        Map<String, TreeMap<Double, Double>> lines = new LinkedHashMap<>();
        for (int i = 0; i < t.rowCount(); i++) {
            if (Double.isNaN(v.getDouble(i))) continue;
            StringJoiner n = new StringJoiner(" ");
            for (StringColumn s : by) n.add(s.name().equals("country") ? s.get(i) : by.size() == 1 ? cut(meaning(t, s, i), 28) : s.get(i));
            lines.computeIfAbsent(by.isEmpty() ? column : n.toString(), k -> new TreeMap<>()).put(tm.getDouble(i), v.getDouble(i));
        }
        if (lines.isEmpty()) throw new IllegalArgumentException("Nothing to draw: " + column + " has no values.");
        if (lines.size() > 12) throw new IllegalArgumentException(lines.size() + " lines are too many for one chart. Keep some countries or codes first, e.g. IMF.country(t, \"ZMB\").");
        Color[] pal = {Plot.BLUE, Plot.ORANGE, new Color(40, 150, 70), new Color(200, 50, 50), new Color(120, 80, 170),
                new Color(0, 150, 160), new Color(140, 140, 140), new Color(170, 110, 40)};
        int k = 0;
        for (var e : lines.entrySet()) {
            double[] x = e.getValue().keySet().stream().mapToDouble(Double::doubleValue).toArray();
            double[] y = e.getValue().values().stream().mapToDouble(Double::doubleValue).toArray();
            Plot.ser(c, e.getKey(), x, y, pal[k++ % pal.length], false).setLineWidth(2f);
        }
        if (k > 1) {
            Plot.compactLegend(c, Styler.LegendPosition.OutsideS);
            c.getStyler().setLegendLayout(Styler.LegendLayout.Horizontal);
            double lo = Double.POSITIVE_INFINITY, hi = Double.NEGATIVE_INFINITY;           // room for the legend above the lines
            for (var l : lines.values()) for (double y : l.values()) { lo = Math.min(lo, y); hi = Math.max(hi, y); }
            if (hi > lo) c.getStyler().setYAxisMax(hi + 0.15 * (hi - lo));
        } else c.getStyler().setLegendVisible(false);
        Plot.show(c);
        return c;
    }

    /** What to call a line: the meaning of a code when the table's dataset has already been described, else the code. */
    private static String meaning(Table t, StringColumn s, int row) {
        String c = s.get(row);
        if (s.name().equals("COUNTRY") || s.name().equals("COUNTERPART_COUNTRY")) return Countries.name(c);
        for (var e : STRUCTURES.entrySet()) if (id(e.getKey()).equals(t.name())) for (Dim d : e.getValue().dims) if (d.id.equals(s.name())) return d.codes.getOrDefault(c, c);
        return c;
    }

    /** The rows between two dates ("" = open end). A year or quarter as end date counts to its last day. */
    public static Table between(Table t, String from, String to) {
        checkDates(from, to);
        Table out = t;
        if (!period(from).isEmpty()) out = out.where(out.dateColumn("date").isOnOrAfter(periodDate(period(from))));
        if (!period(to).isEmpty()) out = out.where(out.dateColumn("date").isOnOrBefore(periodEnd(period(to))));
        return out;
    }

    /** Only the rows where every number column has a value. */
    public static Table complete(Table t) {
        Table out = t;
        for (String n : t.columnNames()) if (t.column(n) instanceof DoubleColumn) out = out.where(out.doubleColumn(n).isNotMissing());
        return out;
    }

    /** Saves a table as CSV; missing values are left empty. */
    public static void writeCsv(Table t, String file) {
        StringBuilder b = new StringBuilder();
        for (int j = 0; j < t.columnCount(); j++) b.append(j == 0 ? "" : ",").append(quote(t.column(j).name()));
        b.append('\n');
        for (int i = 0; i < t.rowCount(); i++) {
            for (int j = 0; j < t.columnCount(); j++) {
                if (j > 0) b.append(',');
                if (t.column(j) instanceof DoubleColumn d) { if (!Double.isNaN(d.getDouble(i))) b.append(d.getDouble(i)); }
                else b.append(quote(t.column(j).getString(i)));
            }
            b.append('\n');
        }
        try {
            Path p = Path.of(file).toAbsolutePath();
            Files.createDirectories(p.getParent());
            Files.writeString(p, b.toString());
            if (!quiet) System.out.println("saved " + t.rowCount() + " rows to " + p);
        } catch (IOException e) { throw new IllegalStateException("Could not write " + file + ": " + e.getMessage()); }
    }

    private static String quote(String s) { return s.matches("(?s).*[\",\\n].*") ? "\"" + s.replace("\"", "\"\"") + "\"" : s; }

    // ------------------------------------------------------------------ countries and dates

    /** The IMF's country codes; an empty list for "all". */
    static List<String> countryCodes(String countries) {
        if (countries == null || countries.isBlank()) throw new IllegalArgumentException("Name at least one country, e.g. \"ZMB\", or \"all\".");
        String s = countries.strip();
        if (s.equalsIgnoreCase("all")) return List.of();
        List<String> parts = new ArrayList<>();
        if (s.contains(",") || s.contains(";")) parts.addAll(List.of(s.split("[,;]")));
        else if (Countries.find(s) != null) parts.add(s);
        else parts.addAll(List.of(s.split("[\\s+]+")));
        LinkedHashSet<String> out = new LinkedHashSet<>();
        for (String p0 : parts) {
            String p = p0.strip(), up = p.toUpperCase(Locale.ROOT);
            if (p.isEmpty()) continue;
            if (up.equals("NEIGHBORS")) up = "NEIGHBOURS";
            if (Countries.MEMBERS.containsKey(up)) { out.addAll(Countries.MEMBERS.get(up)); continue; }
            String c = Countries.find(p);
            if (c == null) throw new IllegalArgumentException("Unknown country \"" + p + "\". Use ISO codes (\"ZMB ZAF\"), or names separated by commas (\"Zambia, South Africa\").");
            out.add(c);
        }
        return new ArrayList<>(out);
    }

    private static String one(String country) {
        List<String> c = countryCodes(country);
        if (c.size() != 1) throw new IllegalArgumentException("Name one country (or one group such as \"World\"), e.g. \"Zambia\".");
        return c.get(0);
    }

    private static void checkDates(String start, String end) {
        String a = period(start), b = period(end);
        if (!a.isEmpty() && !b.isEmpty() && periodDate(a).isAfter(periodEnd(b))) throw new IllegalArgumentException("The start " + start + " is after the end " + end + ".");
    }

    /** A date in the IMF's form: 2000, 2000-Q1, 2000-M01 or 2000-01-31; "" means no limit and "today" is today. */
    static String period(String s) {
        if (s == null) return "";
        String t = s.strip().toUpperCase(Locale.ROOT);
        if (t.isEmpty()) return "";
        if (t.equals("TODAY") || t.equals("NOW")) return LocalDate.now().toString();
        if (t.matches("\\d{4}[- ]?(Q[1-4]|S[12])")) return t.substring(0, 4) + "-" + t.substring(t.length() - 2);
        if (t.matches("\\d{4}(-|/|M|-M)(0?[1-9]|1[0-2])")) return t.substring(0, 4) + "-M" + String.format("%02d", Integer.parseInt(t.substring(4).replaceAll("\\D", "")));
        if (t.matches("\\d{4}") || t.matches("\\d{4}-\\d{2}-\\d{2}")) return t;
        throw new IllegalArgumentException("Unrecognised date \"" + s + "\". Use \"2000\", \"2000Q1\", \"2000-01\" or \"today\".");
    }

    /** The first day of an IMF period: 2020, 2020-Q3, 2020-S2, 2020-M07, 2020-W05, 2020-07-15. */
    public static LocalDate periodDate(String p) {
        int y = Integer.parseInt(p.substring(0, 4));
        if (p.length() == 4) return LocalDate.of(y, 1, 1);
        String r = p.substring(5);
        if (r.startsWith("Q")) return LocalDate.of(y, 3 * Integer.parseInt(r.substring(1)) - 2, 1);
        if (r.startsWith("S")) return LocalDate.of(y, 6 * Integer.parseInt(r.substring(1)) - 5, 1);
        if (r.startsWith("M")) return LocalDate.of(y, Integer.parseInt(r.substring(1)), 1);
        if (r.startsWith("W")) return LocalDate.of(y, 1, 4).with(IsoFields.WEEK_OF_WEEK_BASED_YEAR, Integer.parseInt(r.substring(1))).with(java.time.DayOfWeek.MONDAY);
        if (r.length() == 2) return LocalDate.of(y, Integer.parseInt(r), 1);
        return LocalDate.parse(p.substring(0, 10));
    }

    private static LocalDate periodEnd(String p) {
        LocalDate d = periodDate(p);
        int months = p.length() == 4 ? 12 : p.contains("Q") ? 3 : p.contains("S") ? 6 : p.contains("M") ? 1 : 0;
        return months == 0 ? d : d.plusMonths(months).minusDays(1);
    }

    /** A date as a decimal year: 2000-01-01 is 2000.0 and 2000-04-01 is 2000.25. */
    public static double decYear(LocalDate d) {
        return d.getYear() + (d.getMonthValue() - 1) / 12.0 + (d.getDayOfMonth() - 1) / (12.0 * d.lengthOfMonth());
    }

    // ------------------------------------------------------------------ the CSV answers

    static final class Csv {
        String[] head; List<String[]> rows = new ArrayList<>();

        int col(String id) {
            for (int j = 0; j < head.length; j++) if (head[j].equals(id)) return j;
            throw new IllegalStateException("The IMF's answer has no column " + id + ". Columns: " + String.join(", ", head));
        }
    }

    static Csv parseCsv(String text) {
        Csv d = new Csv();
        List<String> f = new ArrayList<>();
        StringBuilder b = new StringBuilder();
        boolean in = false;
        for (int i = 0; i <= text.length(); i++) {
            char c = i < text.length() ? text.charAt(i) : '\n';
            if (in) {
                if (c != '"') b.append(c);
                else if (i + 1 < text.length() && text.charAt(i + 1) == '"') { b.append('"'); i++; }
                else in = false;
            } else if (c == '"') in = true;
            else if (c == ',' || c == '\n') {
                f.add(b.toString().strip()); b.setLength(0);
                if (c == '\n') {
                    if (f.size() > 1) { if (d.head == null) d.head = f.toArray(new String[0]); else if (f.size() == d.head.length) d.rows.add(f.toArray(new String[0])); }
                    f.clear();
                }
            } else if (c != '\r') b.append(c);
        }
        if (d.head == null) throw new IllegalStateException("The IMF's answer is not a data table: " + cut(text.strip(), 200));
        return d;
    }

    /**
     * The data of a key between two dates; no rows when there are none. The dates are applied here, because the service ignores or
     * misreads them when their form differs from the frequency of the data.
     */
    private static Csv fetchData(String flow, String key, String start, String end) {
        Csv d = parseCsv(fetch(BASE + "data/dataflow/" + flow + "/+/" + key + "?attributes=none", CSV, DATA_AGE));
        LocalDate a = period(start).isEmpty() ? LocalDate.MIN : periodDate(period(start)), b = period(end).isEmpty() ? LocalDate.MAX : periodEnd(period(end));
        int per = d.col("TIME_PERIOD");
        List<String[]> keep = new ArrayList<>();
        for (String[] r : d.rows) {
            if (!r[per].matches("\\d{4}.*")) continue;                               // a row without a period says "nothing here"
            LocalDate x = periodDate(r[per]);
            if (!x.isBefore(a) && !x.isAfter(b)) keep.add(r);
        }
        d.rows = keep;
        return d;
    }

    // ------------------------------------------------------------------ download and cache

    /** The text at an address, from the cache when fresh. */
    private static String fetch(String url, String accept, Duration maxAge) {
        lastStale = false;
        if (downloader != null) return downloader.apply(url);
        Path file = cacheDir().resolve(UUID.nameUUIDFromBytes(url.getBytes(StandardCharsets.UTF_8)) + ".txt");
        try {
            if (Files.exists(file) && Files.getLastModifiedTime(file).toInstant().isAfter(Instant.now().minus(maxAge))) return Files.readString(file);
        } catch (IOException ignored) { }
        if (verbose) System.out.println("IMF: " + url);
        else if (!quiet) System.out.println("IMF: downloading " + cut(url.substring(BASE.length()).replace("data/dataflow/", "").replace("/+", "").replaceAll("\\?.*$", ""), 66) + " ...");
        String why = "";
        for (int attempt = 1; attempt <= 2; attempt++) {
            Answer a = attempt == 1 ? viaJava(url, accept) : viaCurl(url, accept);     // some Windows networks only let curl through
            if (a.status == 200) {
                String body = a.body.startsWith("\uFEFF") ? a.body.substring(1) : a.body;
                try { Files.createDirectories(cacheDir()); Files.writeString(file, body); } catch (IOException ignored) { }
                return body;
            }
            if (a.status == 400 || a.status == 404 || a.status == 413 || a.status == 414 || a.status == 422)
                throw new IllegalArgumentException("The IMF did not accept the request (" + a.status + "): " + cut(a.body.replaceAll("<[^>]*>", " ").strip(), 200) + "\n" + url);
            if (a.status == 429 || a.status == 403) { why = "it answered " + a.status + ", which usually means too many downloads in a short time; wait a while and try again"; break; }
            if (a.status > 0 || why.isEmpty()) why = a.status > 0 ? "it answered " + a.status : a.body;
        }
        try { if (Files.exists(file)) { lastStale = true; return Files.readString(file); } } catch (IOException ignored) { }
        throw new IllegalStateException("Could not get the data from the IMF (api.imf.org): " + why + ".");
    }

    private record Answer(int status, String body) {}

    private static Answer viaJava(String url, String accept) {
        try {
            if (http == null) http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                    .connectTimeout(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.NORMAL).build();
            HttpRequest rq = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(180))
                    .header("User-Agent", UA).header("Accept", accept).header("Accept-Language", "en").build();
            HttpResponse<String> rs = http.send(rq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new Answer(rs.statusCode(), rs.body());
        } catch (IOException e) {
            return new Answer(0, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Answer(0, "interrupted");
        }
    }

    /** With the curl command, which is part of Windows 10 and 11 (IMF_CURL names another one). */
    private static Answer viaCurl(String url, String accept) {
        String exe = System.getenv("IMF_CURL");
        if (exe == null || exe.isBlank()) exe = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win") ? "curl.exe" : "curl";
        Path tmp = null;
        try {
            tmp = Files.createTempFile("njava-imf", ".txt");
            Process p = new ProcessBuilder(exe, "-s", "-L", "--compressed", "--connect-timeout", "15", "--max-time", "240", "-A", UA,
                    "-H", "Accept: " + accept, "-H", "Accept-Language: en", "-o", tmp.toString(), "-w", "%{http_code}", url).start();
            String code = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
            int rc = p.waitFor();
            if (rc != 0) return new Answer(0, "no connection (curl error " + rc + ")");
            return new Answer(Integer.parseInt(code), Files.readString(tmp, StandardCharsets.UTF_8));
        } catch (IOException | NumberFormatException e) {
            return new Answer(0, "no connection");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Answer(0, "interrupted");
        } finally {
            if (tmp != null) try { Files.deleteIfExists(tmp); } catch (IOException ignored) { }
        }
    }

    // ------------------------------------------------------------------ small helpers

    private static StringColumn[] cols(String... names) { return Arrays.stream(names).map(StringColumn::create).toArray(StringColumn[]::new); }
    private static String id(String flow) { return flow.substring(flow.indexOf('/') + 1); }
    private static String staleNote() { return Out.reading("No connection to the IMF, so this is an older copy from " + cacheDir() + ".") + "\n"; }
    private static String cut(String s, int n) { return s.length() <= n ? s : s.substring(0, n - 3) + "..."; }
    private static double number(String s) { try { return s.isBlank() ? Double.NaN : Double.parseDouble(s); } catch (NumberFormatException e) { return Double.NaN; } }
    private static String minMax(StringColumn p) {
        String a = null, b = null;
        for (String s : p) { if (a == null || s.compareTo(a) < 0) a = s; if (b == null || s.compareTo(b) > 0) b = s; }
        return a == null ? "-" : a + " to " + b;
    }
    private static String str(Object o) { return o == null ? "" : o.toString(); }
    @SuppressWarnings("unchecked") private static Map<String, Object> map(Object o) { return o instanceof Map ? (Map<String, Object>) o : Map.of(); }
    @SuppressWarnings("unchecked") private static List<Object> list(Object o) { return o instanceof List ? (List<Object>) o : List.of(); }
    private static String name(Map<String, Object> m) {
        String n = str(m.get("name"));
        return n.isEmpty() ? str(map(m.get("names")).get("en")) : n;
    }
}
