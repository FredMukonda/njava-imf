// IMF data in NJava (package njava.imf): first steps, with Zambia and its neighbours.
// Workbench: paste it into the console. Needs internet the first time (answers are kept for a day); no key is needed.

// ===== Step 1: the ready-made indicators ============================================
IMF.indicators();

// ===== Step 2: yearly figures and projections (World Economic Outlook) ==============
Table t = IMF.get("Zambia, Malawi, Tanzania, Sub-Saharan Africa", "growth inflation public_debt", "2005", "2028");
IMF.plot(t, "growth");
IMF.plot(IMF.between(t, "2010", "2028"), "public_debt");

// ===== Step 3: print a table, and pick from it ======================================
Data.show(IMF.country(t, "Zambia"));                // one country
Data.show(IMF.wide(t, "inflation"));                // one column per country
Table all = IMF.get("Zambia, neighbours", "gdp_per_capita growth current_account", "2025", "2025");
Data.show(all);                                     // Zambia and its eight neighbours in one year

// ===== Step 4: how the IMF changed its mind =========================================
Table o = IMF.outlook("Zambia", "growth", "2022", "2030");
IMF.plot(o, "value");                               // one line per edition of the outlook

// ===== Step 5: monthly data =========================================================
Table m = IMF.get("Zambia", "inflation food_inflation exchange_rate", "M", "2015", "today");
IMF.plot(m, "exchange_rate");
Data.show(m.last(6));                               // the latest months

// ===== Step 6: commodity prices =====================================================
IMF.commodities();
Table c = IMF.commodity("copper cobalt oil maize", "M", "2000", "");
IMF.plot(c, "copper");

// ===== Step 7: who Zambia trades with ===============================================
Table buyers = IMF.partners("Zambia", "exports");
Table sellers = IMF.partners("Zambia", "imports", 0, 10);
Table x = IMF.trade("Zambia", "China, Switzerland, DR Congo, South Africa", "exports", "2000", "");
IMF.plot(x, "exports");

// ===== Step 8: any other IMF dataset ================================================
IMF.search("financial soundness");                  // find it
IMF.info("FSIC", "Zambia");                         // what it has for Zambia
IMF.codes("FSIC", "INDICATOR", "return", "Zambia"); // the codes of one dimension
String pick = "COUNTRY=ZMB+MWI+KEN SECTOR=S12CFSI INDICATOR=ROE_CFSI_PT FREQUENCY=A";
Table z = IMF.query("FSIC", pick, "2010", "");      // return on equity of banks
IMF.plot(z, "value");
Data.show(IMF.wide(z, "COUNTRY"));

// ===== Step 9: save to CSV ==========================================================
IMF.writeCsv(t, "output/imf_neighbours.csv");
