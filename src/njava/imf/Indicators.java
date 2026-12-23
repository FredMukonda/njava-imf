package njava.imf;

/** The ready-made indicators of {@link IMF#get} and the commodities of {@link IMF#commodity}. */
final class Indicators {
    private Indicators() {}

    private static void weo(String name, String code, double divide, String description, String unit) {
        IMF.define(name, "WEO", "{c}." + code + ".{f}", "A", divide, description, unit);
    }

    static void register() {
        // World Economic Outlook: yearly, with projections about five years ahead
        weo("growth", "NGDP_RPCH", 1, "Real GDP growth", "%");
        weo("gdp", "NGDPD", 1e9, "GDP, current prices", "US$ billion");
        weo("gdp_local", "NGDP", 1e9, "GDP, current prices", "billion, own currency");
        weo("gdp_per_capita", "NGDPDPC", 1, "GDP per person, current prices", "US$");
        weo("gdp_ppp", "PPPGDP", 1e9, "GDP at purchasing power parity", "international $ billion");
        weo("gdp_per_capita_ppp", "PPPPC", 1, "GDP per person at purchasing power parity", "international $");
        weo("inflation", "PCPIPCH", 1, "Consumer price inflation, yearly average", "%");
        IMF.define("inflation", "CPI", "{c}.CPI._T.YOY_PCH_PA_PT.{f}", "MQ", 1, "Consumer price inflation, on a year ago", "%");
        weo("inflation_end", "PCPIEPCH", 1, "Consumer price inflation, end of year", "%");
        IMF.define("food_inflation", "CPI", "{c}.CPI.CP01.YOY_PCH_PA_PT.{f}", "MQA", 1, "Food price inflation, on a year ago", "%");
        IMF.define("cpi", "CPI", "{c}.CPI._T.IX.{f}", "MQA", 1, "Consumer price index", "index");
        weo("unemployment", "LUR", 1, "Unemployment rate", "%");
        IMF.define("unemployment_survey", "LS", "{c}.U.PT.{f}", "MQA", 1, "Unemployment rate, as countries report it", "%");
        weo("population", "LP", 1e6, "Population", "million");
        weo("investment", "NID_NGDP", 1, "Investment (gross capital formation)", "% of GDP");
        weo("saving", "NGSD_NGDP", 1, "Gross national saving", "% of GDP");
        // government
        weo("revenue", "GGR_NGDP", 1, "Government revenue", "% of GDP");
        weo("expenditure", "GGX_NGDP", 1, "Government expenditure", "% of GDP");
        weo("budget_balance", "GGXCNL_NGDP", 1, "Government net lending (+) or borrowing (-)", "% of GDP");
        weo("primary_balance", "GGXONLB_NGDP", 1, "Government primary balance", "% of GDP");
        weo("public_debt", "GGXWDG_NGDP", 1, "Government gross debt", "% of GDP");
        IMF.define("tax_revenue", "WORLD", "{c}.G11_POGDP_PT_R.POGDP_PT.{f}", "A", 1, "Tax revenue", "% of GDP");
        // the outside world
        weo("current_account", "BCA_NGDPD", 1, "Current account balance", "% of GDP");
        weo("export_volume", "TX_RPCH", 1, "Growth of export volume, goods and services", "%");
        weo("import_volume", "TM_RPCH", 1, "Growth of import volume, goods and services", "%");
        IMF.define("exports", "IMTS", "{c}.XG_FOB_USD.G001.{f}", "MQA", 1e6, "Goods exports", "US$ million");
        IMF.define("imports", "IMTS", "{c}.MG_CIF_USD.G001.{f}", "MQA", 1e6, "Goods imports", "US$ million");
        IMF.define("remittances", "BOP", "{c}.CD_T.D752_S1W.USD.{f}", "QA", 1e6, "Personal transfers received (remittances)", "US$ million");
        IMF.define("fdi_inflow", "BOP", "{c}.L_NIL_T.D_F.USD.{f}", "QA", 1e6, "Direct investment, net liabilities taken on", "US$ million");
        IMF.define("commodity_terms_of_trade", "CTOT", "{c}.CEMPI_CTOTNX_TT.R_FW_IX.{f}", "M", 1, "Commodity net export price index", "index");
        // exchange rates and reserves
        IMF.define("exchange_rate", "ER", "{c}.XDC_USD.PA_RT.{f}", "MQA", 1, "Exchange rate, period average", "own currency per US$");
        IMF.define("exchange_rate_end", "ER", "{c}.XDC_USD.EOP_RT.{f}", "MQA", 1, "Exchange rate, end of period", "own currency per US$");
        IMF.define("neer", "EER", "{c}.NEER_IX_RY2010_ACW.{f}", "MQA", 1, "Nominal effective exchange rate, 2010 = 100", "index");
        IMF.define("reer", "EER", "{c}.REER_IX_RY2010_ACW_RCPI.{f}", "MQA", 1, "Real effective exchange rate, 2010 = 100", "index");
        IMF.define("reserves", "IL", "{c}.TRGMV_REVS.USD.{f}", "MQA", 1e6, "International reserves, gold included", "US$ million");
        IMF.define("imf_credit", "FA", "{c}.CLIMF_USD.{f}", "MQA", 1e6, "IMF credit and loans outstanding", "US$ million");
        // money, interest rates and banks
        IMF.define("broad_money", "MFS_MA", "{c}.BM_MAI.XDC.{f}", "MQA", 1e6, "Broad money", "million, own currency");
        IMF.define("private_credit", "MFS_DC", "{c}.DCORP_A_ACO_PS.XDC.{f}", "MQA", 1e6, "Bank credit to the private sector", "million, own currency");
        IMF.define("policy_rate", "MFS_IR", "{c}.MFS166_RT_PT_A_PT.{f}", "MQA", 1, "Central bank policy rate", "% a year");
        IMF.define("discount_rate", "MFS_IR", "{c}.DISR_RT_PT_A_PT.{f}", "MQA", 1, "Central bank discount rate", "% a year");
        IMF.define("tbill_rate", "MFS_IR", "{c}.GSTBILY_RT_PT_A_PT.{f}", "MQA", 1, "Treasury bill yield", "% a year");
        IMF.define("deposit_rate", "MFS_IR", "{c}.MFS135_RT_PT_A_PT.{f}", "MQA", 1, "Deposit rate", "% a year");
        IMF.define("lending_rate", "MFS_IR", "{c}.MFS162_RT_PT_A_PT.{f}", "MQA", 1, "Lending rate", "% a year");
        IMF.define("npl", "FSIC", "{c}.S12CFSI.AQ12_CFSI_PT.{f}", "MQA", 1, "Banks: bad loans", "% of loans");
        IMF.define("bank_capital", "FSIC", "{c}.S12CFSI.FSI688_CFSI_PT.{f}", "MQA", 1, "Banks: regulatory capital", "% of risk-weighted assets");
        IMF.define("bank_roa", "FSIC", "{c}.S12CFSI.ROA_CFSI_PT.{f}", "MQA", 1, "Banks: return on assets", "%");
        IMF.define("private_debt", "GDD", "{c}.F3T4_PS_POGDP_PT.{f}", "A", 1, "Private debt, loans and debt securities", "% of GDP");
        IMF.define("financial_development", "FDI", "{c}.FD_IX.{f}", "A", 1, "Financial development index", "0 to 1");
        IMF.define("mobile_money", "FAS", "{c}.FA63._Z._Z._T.PTADLT_NUM.{f}", "A", 1, "Active mobile money accounts", "per 1,000 adults");
        // Sub-Saharan Africa only (Regional Economic Outlook)
        IMF.define("import_cover", "AFRREO", "{c}.IAR_BP6_MI.{f}", "A", 1, "Reserves, Sub-Saharan Africa only", "months of imports");
        IMF.define("external_debt", "AFRREO", "{c}.DG_GDP.{f}", "A", 1, "Gross external debt, Sub-Saharan Africa only", "% of GDP");
        IMF.define("money_growth", "AFRREO", "{c}.FMB_PCH.{f}", "A", 1, "Broad money growth, Sub-Saharan Africa only", "%");
        IMF.define("credit_growth", "AFRREO", "{c}.FDSAOP_PCH.{f}", "A", 1, "Private credit growth, Sub-Saharan Africa only", "%");
    }

    /** name, IMF code, unit. */
    static final String[][] COMMODITIES = {
            {"copper", "PCOPP", "US$ a tonne"}, {"cobalt", "PCOBA", "US$ a pound"}, {"nickel", "PNICK", "US$ a tonne"}, {"zinc", "PZINC", "US$ a tonne"},
            {"lead", "PLEAD", "US$ a tonne"}, {"aluminium", "PALUM", "US$ a tonne"}, {"tin", "PTIN", "US$ a tonne"}, {"iron_ore", "PIORECR", "US$ a tonne"},
            {"manganese", "PMANGELE", "US$ a tonne"}, {"uranium", "PURAN", "US$ a pound"}, {"gold", "PGOLD", "US$ an ounce"}, {"silver", "PSILVER", "US$ an ounce"},
            {"platinum", "PPLAT", "US$ an ounce"}, {"oil", "POILAPSP", "US$ a barrel, average of three"}, {"brent", "POILBRE", "US$ a barrel"},
            {"coal", "PCOALSA", "US$ a tonne, South Africa"}, {"natural_gas", "PNGASEU", "US$ per million BTU, Europe"}, {"maize", "PMAIZMT", "US$ a tonne"},
            {"wheat", "PWHEAMT", "US$ a tonne"}, {"rice", "PRICENPQ", "US$ a tonne"}, {"soybeans", "PSOYB", "US$ a tonne"}, {"groundnuts", "PGNUTS", "US$ a tonne"},
            {"sugar", "PSUGAISA", "US cents a pound"}, {"cotton", "PCOTTIND", "US cents a pound"}, {"coffee", "PCOFFOTM", "US cents a pound, arabica"},
            {"cocoa", "PCOCO", "US$ a tonne"}, {"tea", "PTEA", "US cents a kilogram"}, {"beef", "PBEEF", "US cents a pound"}, {"urea", "PUREA", "US$ a ton"},
            {"all_index", "PALLFNF", "index, 2016 = 100"}, {"nonfuel_index", "PNFUEL", "index, 2016 = 100"}, {"energy_index", "PNRG", "index, 2016 = 100"},
            {"metals_index", "PMETA", "index, 2016 = 100"}, {"food_index", "PFOOD", "index, 2016 = 100"}, {"fertilizer_index", "PFERT", "index, 2016 = 100"},
    };
}
