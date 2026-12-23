# njava-imf

**IMF data: World Economic Outlook, prices, exchange rates, trade, commodities and any other IMF dataset**, a package for [NJava](https://github.com/FredMukonda), the pure-Java econometrics platform.

It reads the web service of the IMF's data portal (api.imf.org) into tables. No key is needed.

## Install

In the NJava Workbench (or the `njava` console), type:

```java
xenoInstall("imf");
```

## Ready-made indicators

```java
Table t = IMF.get("Zambia, Malawi, Tanzania", "growth inflation public_debt", "2005", "2028");    // yearly
Table m = IMF.get("ZMB ZAF", "inflation exchange_rate", "M", "2015", "today");                    // "M" or "Q"
IMF.plot(t, "growth");
Table zambia = IMF.country(t, "Zambia");    // one country, ready for Data.col, Ols and Var
Table w = IMF.wide(t, "growth");            // one column per country
```

Countries are ISO codes, names separated by commas, or `"all"`. `"neighbours"` means Zambia's eight neighbours;
`SADC`, `COMESA`, `EAC` and `SACU` mean their members. IMF groups such as `"World"`, `"Sub-Saharan Africa"` and
`"Advanced Economies"` work in the World Economic Outlook. Rename an indicator with `infl=inflation`.

| name | frequencies | what it is | IMF dataset |
|---|---|---|---|
| `growth` | A | Real GDP growth, % | WEO |
| `gdp` | A | GDP, current prices, US$ billion | WEO |
| `gdp_local` | A | GDP, current prices, billion, own currency | WEO |
| `gdp_per_capita` | A | GDP per person, current prices, US$ | WEO |
| `gdp_ppp` | A | GDP at purchasing power parity, international $ billion | WEO |
| `gdp_per_capita_ppp` | A | GDP per person at purchasing power parity, international $ | WEO |
| `inflation` | M Q A | Consumer price inflation, yearly average, % | WEO, CPI |
| `inflation_end` | A | Consumer price inflation, end of year, % | WEO |
| `food_inflation` | M Q A | Food price inflation, on a year ago, % | CPI |
| `cpi` | M Q A | Consumer price index, index | CPI |
| `unemployment` | A | Unemployment rate, % | WEO |
| `unemployment_survey` | M Q A | Unemployment rate, as countries report it, % | LS |
| `population` | A | Population, million | WEO |
| `investment` | A | Investment (gross capital formation), % of GDP | WEO |
| `saving` | A | Gross national saving, % of GDP | WEO |
| `revenue` | A | Government revenue, % of GDP | WEO |
| `expenditure` | A | Government expenditure, % of GDP | WEO |
| `budget_balance` | A | Government net lending (+) or borrowing (-), % of GDP | WEO |
| `primary_balance` | A | Government primary balance, % of GDP | WEO |
| `public_debt` | A | Government gross debt, % of GDP | WEO |
| `tax_revenue` | A | Tax revenue, % of GDP | WORLD |
| `current_account` | A | Current account balance, % of GDP | WEO |
| `export_volume` | A | Growth of export volume, goods and services, % | WEO |
| `import_volume` | A | Growth of import volume, goods and services, % | WEO |
| `exports` | M Q A | Goods exports, US$ million | IMTS |
| `imports` | M Q A | Goods imports, US$ million | IMTS |
| `remittances` | Q A | Personal transfers received (remittances), US$ million | BOP |
| `fdi_inflow` | Q A | Direct investment, net liabilities taken on, US$ million | BOP |
| `commodity_terms_of_trade` | M | Commodity net export price index, index | CTOT |
| `exchange_rate` | M Q A | Exchange rate, period average, own currency per US$ | ER |
| `exchange_rate_end` | M Q A | Exchange rate, end of period, own currency per US$ | ER |
| `neer` | M Q A | Nominal effective exchange rate, 2010 = 100, index | EER |
| `reer` | M Q A | Real effective exchange rate, 2010 = 100, index | EER |
| `reserves` | M Q A | International reserves, gold included, US$ million | IL |
| `imf_credit` | M Q A | IMF credit and loans outstanding, US$ million | FA |
| `broad_money` | M Q A | Broad money, million, own currency | MFS_MA |
| `private_credit` | M Q A | Bank credit to the private sector, million, own currency | MFS_DC |
| `policy_rate` | M Q A | Central bank policy rate, % a year | MFS_IR |
| `discount_rate` | M Q A | Central bank discount rate, % a year | MFS_IR |
| `tbill_rate` | M Q A | Treasury bill yield, % a year | MFS_IR |
| `deposit_rate` | M Q A | Deposit rate, % a year | MFS_IR |
| `lending_rate` | M Q A | Lending rate, % a year | MFS_IR |
| `npl` | M Q A | Banks: bad loans, % of loans | FSIC |
| `bank_capital` | M Q A | Banks: regulatory capital, % of risk-weighted assets | FSIC |
| `bank_roa` | M Q A | Banks: return on assets, % | FSIC |
| `private_debt` | A | Private debt, loans and debt securities, % of GDP | GDD |
| `financial_development` | A | Financial development index, 0 to 1 | FDI |
| `mobile_money` | A | Active mobile money accounts, per 1,000 adults | FAS |
| `import_cover` | A | Reserves, Sub-Saharan Africa only, months of imports | AFRREO |
| `external_debt` | A | Gross external debt, Sub-Saharan Africa only, % of GDP | AFRREO |
| `money_growth` | A | Broad money growth, Sub-Saharan Africa only, % | AFRREO |
| `credit_growth` | A | Private credit growth, Sub-Saharan Africa only, % | AFRREO |

Figures from the World Economic Outlook (WEO) and the regional outlook (AFRREO) run a few years ahead, as **IMF
projections**. `IMF.between(t, "", "2025")` leaves them out. `IMF.define(...)` adds an indicator of your own.

## How projections changed

```java
Table o = IMF.outlook("Zambia", "growth", "2022", "2030");
IMF.plot(o, "value");       // one line per edition of the World Economic Outlook
```

It compares the latest edition with the earlier ones that the IMF keeps online, and says which year is the last with
actual data.

## Commodity prices

```java
IMF.commodities();
Table c = IMF.commodity("copper cobalt oil maize", "M", "2000", "");
```

## Trade by partner

```java
IMF.partners("Zambia", "exports");                                             // the latest year
IMF.trade("Zambia", "China, DR Congo, South Africa", "exports", "2000", "");   // year by year; "M" and "Q" also work
```

## Any other dataset

```java
IMF.search("financial soundness");                    // find it; IMF.search("") lists them all
IMF.info("FSIC", "Zambia");                           // its dimensions, and what it has for Zambia
IMF.codes("FSIC", "INDICATOR", "return", "Zambia");   // the codes of one dimension
Table z = IMF.query("FSIC", "COUNTRY=ZMB+MWI SECTOR=S12CFSI INDICATOR=ROE_CFSI_PT FREQUENCY=A", "2010", "");
```

A dimension left out of the filter means all its codes. A request for more than 6,000 series is refused, because whole
datasets can be hundreds of megabytes.

## What the IMF has for Zambia

Checked in December 2026. Prices, exchange rates, money, trade and the outlook are up to date. Interest rates
(deposit, lending, treasury bill, discount) stop in June 2021 and there is no policy rate: use the
[macrozm](https://github.com/FredMukonda/njava-macrozm) package, which reads the Bank of Zambia. `unemployment` (from the
outlook) has no Zambia; `unemployment_survey` has. The financial development index stops in 2020.

## Downloads

Answers are kept for a day, and lists of datasets and codes for a month, in `.njava/imf` in your home folder.
`IMF.refresh()` empties it, `IMF.quiet(true)` stops the reports, `IMF.verbose(true)` prints the addresses.
This package is not endorsed by the IMF. When you publish results, cite the IMF dataset; the
[IMF's terms](https://www.imf.org/external/terms.htm) apply to its data.

## Examples

- `imf_basics`: indicators, projections, prices, trade partners and any dataset, for Zambia and its neighbours
- `imf_kwacha_var`: copper, the kwacha and consumer prices in a small monthly VAR

## For the author: changing the package

1. Edit the sources in `src/njava/imf/`.
2. Build `jar/imf.jar`: `build.bat` (Windows), or in NJava: `njava.Pkg.build("C:/.../njava-imf")`.
3. Test without internet: `/open tests/run_tests.jsh` in the console, started from this folder.
4. Raise `Version` in `DESCRIPTION`, commit and push.
