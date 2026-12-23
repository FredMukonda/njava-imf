// Offline tests of njava.imf on saved IMF answers. In the NJava console, from this folder: /open tests/run_tests.jsh
import java.time.LocalDate;
int failed = 0;
int done = 0;
void check(String what, boolean ok) { done++; System.out.println((ok ? "ok      " : "FAILED  ") + what); if (!ok) failed++; }
String err(Runnable r) { try { r.run(); return ""; } catch (RuntimeException e) { return String.valueOf(e.getMessage()); } }
String file(String n) { try { return Files.readString(Path.of("tests/data", n)); } catch (IOException e) { throw new UncheckedIOException(e); } }
List<String> asked = new ArrayList<>();
String last() { return asked.get(asked.size() - 1); }
String answer(String u) {
    asked.add(u);
    if (u.contains("/sdmx/2.1/")) return file("last_actual.csv");
    if (u.contains("structure/dataflow/all/")) return file("flows.json");
    if (u.contains("structure/dataflow/IMF.STA/CPI/")) return file("cpi_structure.json");
    if (u.contains("availability/") && u.contains("ZMB.CPI._T+CP01")) return file("available.json");
    if (u.contains("availability/") && u.contains("ZMB")) return "{\"data\":{\"dataConstraints\":[{\"annotations\":[{\"id\":\"series_count\",\"title\":\"0\"}]}]}}";
    if (u.contains("availability/")) return file("available_all.json");
    if (u.contains("WEO_2025_OCT")) return file("growth_oct2025.csv");
    if (u.contains("/WEO/") && u.contains("NGDP_RPCH")) return file("growth.csv");
    if (u.contains("/WEO/") && u.contains("NGDPD.")) return file("gdp.csv");
    if (u.contains("/PCPS/")) return file("prices.csv");
    if (u.contains("/IMTS/")) return file("partners.csv");
    if (u.contains("/CPI/") && u.contains("CP01")) return file("cpi_query.csv");
    if (u.contains("/CPI/")) return file("inflation.csv");
    return file("empty.csv");
}
IMF.downloader(u -> answer(u));
IMF.quiet(true);
Table g = IMF.get("Zambia, Malawi, World", "g=growth", "2020", "2025");
check("get: rows and columns", g.rowCount() == 18 && g.columnNames().equals(List.of("country", "iso3", "period", "date", "time", "g")));
check("get: a value", Math.abs(IMF.between(IMF.country(g, "ZMB"), "2024", "2024").doubleColumn("g").getDouble(0) - 3.820048) < 1e-9);
check("get: the address", last().endsWith("data/dataflow/IMF.RES/WEO/+/ZMB+MWI+G001.NGDP_RPCH.A?attributes=none"));
check("get: units", Math.abs(IMF.get("ZMB", "gdp", "2031", "2031").doubleColumn("gdp").getDouble(0) - 63.926784) < 1e-9);
Table w = IMF.wide(g, "g");
check("wide: countries by ISO code, groups by name", w.rowCount() == 6 && w.containsColumn("ZMB") && w.containsColumn("World"));
Table m = IMF.get("ZMB MWI", "inflation", "M", "2025-11", "2026M02");
check("monthly data and dates", m.rowCount() == 8 && m.stringColumn("period").get(0).equals("2025-M11") && m.dateColumn("date").get(0).equals(LocalDate.of(2025, 11, 1)));
check("monthly inflation comes from the CPI dataset", last().contains("/CPI/+/ZMB+MWI.CPI._T.YOY_PCH_PA_PT.M"));
Table n = IMF.get("ZMB", "growth unemployment", "2024", "2025");
check("a column without data is NaN", n.rowCount() == 6 && Double.isNaN(n.doubleColumn("unemployment").getDouble(0)) && IMF.complete(n).rowCount() == 0);
Table o = IMF.outlook("Zambia", "growth", "2024", "2026");
check("outlook: one series per edition", o.stringColumn("edition").countUnique() == 2 && IMF.wide(IMF.outlook("Zambia", "gdp", "2024", "2024"), "edition").containsColumn("latest"));
check("outlook: other indicators explained", err(() -> IMF.outlook("Zambia", "reer")).contains("World Economic Outlook indicator"));
Table c = IMF.commodity("cu=copper food_index", "A", "2020", "2025");
check("commodity: prices in US$, indices as index", c.rowCount() == 6 && c.doubleColumn("cu").getDouble(5) > 5000 && c.doubleColumn("food_index").getDouble(5) < 500);
check("commodity: unknown name explained", err(() -> IMF.commodity("unobtainium", "A", "", "")).contains("IMF.commodities()"));
Table p = IMF.partners("Zambia", "exports", 2025, 5);
check("partners: single countries, largest first", p.rowCount() == 5 && p.stringColumn("iso3").get(0).equals("CAN") && p.doubleColumn("value").getDouble(0) >= p.doubleColumn("value").getDouble(1));
check("partners: shares of the total", Math.abs(p.doubleColumn("share").getDouble(0) - 100 * 3437592236.0 / 13325992604.0) < 1e-6);
Table q = IMF.query("CPI", "COUNTRY=ZMB INDEX_TYPE=CPI COICOP_1999=_T+CP01 TYPE_OF_TRANSFORMATION=YOY_PCH_PA_PT FREQUENCY=M", "2026", "2026-03");
check("query: the key follows the dimensions", last().contains("/CPI/+/ZMB.CPI._T+CP01.YOY_PCH_PA_PT.M?"));
check("query: rows, columns, wide", q.rowCount() == 6 && q.containsColumn("COICOP_1999") && IMF.wide(q, "COICOP_1999").containsColumn("CP01"));
check("query: an IMF key and the portal's dataset name", IMF.query("IMF.STA:CPI(5.0.0)", "ZMB.CPI._T+CP01.YOY_PCH_PA_PT.M", "2026", "2026-03").rowCount() == 6);
check("query: wrong code explained", err(() -> IMF.query("CPI", "COICOP_1999=CP99")).contains("COICOP_1999 has no code CP99"));
check("query: wrong dimension explained", err(() -> IMF.query("CPI", "REF_AREA=ZMB")).contains("COUNTRY, INDEX_TYPE"));
check("query: nothing there explained", err(() -> IMF.query("CPI", "COUNTRY=ZMB COICOP_1999=CP12")).contains("no data for this selection"));
check("query: far too much explained", err(() -> IMF.query("CPI", "all")).contains("too many for one download"));
check("codes with data only, and labels", IMF.codeTable("CPI", "INDEX_TYPE").rowCount() < 10 && IMF.label("CPI", "COICOP_1999", "CP06").equals("Health"));
check("datasets", IMF.datasets().stringColumn("dataset").contains("PCPS") && err(() -> IMF.info("NOPE")).contains("IMF.search"));
check("wrong indicator explained", err(() -> IMF.get("ZMB", "grwoth")).contains("IMF.indicators()"));
check("wrong frequency explained", err(() -> IMF.get("ZMB", "gdp", "Q", "", "")).contains("frequency A"));
check("wrong country explained", err(() -> IMF.get("Narnia", "growth")).contains("Unknown country"));
check("start after end explained", err(() -> IMF.get("ZMB", "growth", "2024", "2020")).contains("after the end"));
check("no data explained", err(() -> IMF.get("ZMB", "growth", "2090", "2091")).contains("The IMF has no growth"));
IMF.get("neighbours", "growth");
check("Zambia's neighbours", last().contains("/AGO+BWA+COD+MWI+MOZ+NAM+TZA+ZWE."));
IMF.get("Sub-Saharan Africa, DR Congo, South Korea, UK", "growth");
check("names of countries and groups", last().contains("/G603+COD+KOR+GBR."));
check("dates", IMF.periodDate("2020-Q3").equals(LocalDate.of(2020, 7, 1)) && IMF.periodDate("2020-S2").equals(LocalDate.of(2020, 7, 1)) && IMF.periodDate("2025-M06").equals(LocalDate.of(2025, 6, 1)) && IMF.decYear(LocalDate.of(2000, 4, 1)) == 2000.25);
IMF.downloader(null); IMF.quiet(false);
System.out.println(failed == 0 && done == 31 ? "All 31 tests passed." : failed + " failed, " + (31 - done) + " did not run.");
