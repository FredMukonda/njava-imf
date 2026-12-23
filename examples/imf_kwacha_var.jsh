// IMF data in NJava: copper, the kwacha and inflation in Zambia, a small monthly VAR.
// Workbench: paste it into the console. Needs internet the first time (answers are kept for a day); no key is needed.

// ===== Step 1: three monthly series =================================================
Table z = IMF.complete(IMF.get("Zambia", "cpi exchange_rate", "M", "2012-01", "today"));
Table c = IMF.commodity("copper", "M", "2012-01", "today");
IMF.plot(z, "exchange_rate");
IMF.plot(c, "copper");

// ===== Step 2: put them on the same months ==========================================
Map<String, Double> price = new HashMap<>();
for (int i = 0; i < c.rowCount(); i++) price.put(c.stringColumn("period").get(i), c.doubleColumn("copper").getDouble(i));
int n = z.rowCount();
double[] cpi = Data.col(z, "cpi");
double[] kwacha = Data.col(z, "exchange_rate");
double[] copper = new double[n];
for (int i = 0; i < n; i++) copper[i] = price.get(z.stringColumn("period").get(i));
System.out.println(n + " months, " + z.stringColumn("period").get(0) + " to " + z.stringColumn("period").get(n - 1));

// ===== Step 3: monthly growth, 100 times the change in logs =========================
double[] dcopper = new double[n - 1];
double[] dkwacha = new double[n - 1];       // up = the kwacha loses value
double[] dprices = new double[n - 1];
for (int i = 1; i < n; i++) {
    dcopper[i - 1] = 100 * Math.log(copper[i] / copper[i - 1]);
    dkwacha[i - 1] = 100 * Math.log(kwacha[i] / kwacha[i - 1]);
    dprices[i - 1] = 100 * Math.log(cpi[i] / cpi[i - 1]);
}
Stats.describe(new String[]{"copper", "kwacha per US$", "consumer prices"}, dcopper, dkwacha, dprices);

// ===== Step 4: the VAR ==============================================================
// Order: copper first (a world price), then the exchange rate, then prices.
String[] names = {"copper", "kwacha", "prices"};
Var.select(names, 6, dcopper, dkwacha, dprices);
// Every criterion picks one lag.
Var v = Var.fit(names, 1, dcopper, dkwacha, dprices);
v.summary();
v.grangerAll();
v.irf(12);
// Consumer prices are not seasonally adjusted, and the ordering is an assumption: read the responses as a
// description of how the three move together, not as proof of cause.
