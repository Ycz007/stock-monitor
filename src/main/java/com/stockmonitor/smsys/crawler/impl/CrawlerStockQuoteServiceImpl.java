package com.stockmonitor.smsys.crawler.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.stockmonitor.smsys.crawler.CrawlerStockQuoteService;
import com.stockmonitor.smsys.crawler.CrawlLogHelper;
import com.stockmonitor.smsys.entity.TCrawlData;
import com.stockmonitor.smsys.entity.TStockQuote;
import com.stockmonitor.smsys.entity.TSystemConfig;
import com.stockmonitor.smsys.mapper.TCrawlDataMapper;
import com.stockmonitor.smsys.mapper.TStockQuoteMapper;
import com.stockmonitor.smsys.mapper.TSystemConfigMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 个股行情爬虫 - 多市场实时行情:
 *   A股 (sh/sz) → parseAshareLine
 *   港股 (hk)    → parseHkLine
 *   美股/欧/澳 (gb_) → parseGbLine
 *
 * 写入两份数据:
 *   1. t_crawl_data  → 分时记录（一天多条，展示价格变化）
 *   2. t_stock_quote → 每日快照（一天一条，展示最新行情）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrawlerStockQuoteServiceImpl implements CrawlerStockQuoteService {

    private final TCrawlDataMapper crawlDataMapper;
    private final TStockQuoteMapper stockQuoteMapper;
    private final TSystemConfigMapper systemConfigMapper;
    private final CrawlLogHelper crawlLogHelper;

    private static final String JOB_NAME = "CrawlerStockQuote";
    private static final String SINA_URL = "http://hq.sinajs.cn/list=";

    private static final List<String> DEFAULT_STOCKS = Arrays.asList(
            // ================================================================
            //  ASIA — 中国指数 (s_ 前缀)
            // ================================================================
            "s_sh000001", // 上证指数
            "s_sz399001", // 深证成指
            "s_sz399005", // 中小100
            "s_sz399006", // 创业板指
            "s_sh000300", // 沪深300
            "s_sh000016", // 上证50
            "s_sh000905", // 中证500
            "s_sh000688", // 科创50
            "s_sh000852", // 中证1000

            // ================================================================
            //  ASIA — A股蓝筹 (sh 上海)
            // ================================================================
            // 白酒消费
            "sh600519", // 贵州茅台
            "sh600809", // 山西汾酒
            "sh600887", // 伊利股份
            "sh603288", // 海天味业
            "sh600276", // 恒瑞医药
            // 金融
            "sh601318", // 中国平安
            "sh600036", // 招商银行
            "sh601398", // 工商银行
            "sh601166", // 兴业银行
            "sh600030", // 中信证券
            "sh601688", // 华泰证券
            "sh601628", // 中国人寿
            // 能源电力
            "sh601857", // 中国石油
            "sh600028", // 中国石化
            "sh601088", // 中国神华
            "sh600900", // 长江电力
            "sh601012", // 隆基绿能
            "sh600438", // 通威股份
            // 科技制造
            "sh601138", // 工业富联
            "sh603501", // 韦尔股份
            "sh688981", // 中芯国际
            "sh600104", // 上汽集团
            "sh601899", // 紫金矿业
            // 基建地产
            "sh601668", // 中国建筑
            "sh600048", // 保利发展
            "sh600585", // 海螺水泥

            // ================================================================
            //  ASIA — A股蓝筹 (sz 深圳)
            // ================================================================
            // 金融地产
            "sz000001", // 平安银行
            "sz002142", // 宁波银行
            // 白酒消费
            "sz000858", // 五粮液
            "sz000568", // 泸州老窖
            "sz002304", // 洋河股份
            // 家电
            "sz000333", // 美的集团
            "sz000651", // 格力电器
            // 新能源
            "sz300750", // 宁德时代
            "sz002594", // 比亚迪
            "sz300274", // 阳光电源
            "sz300014", // 亿纬锂能
            // 科技
            "sz002415", // 海康威视
            "sz000725", // 京东方A
            "sz002475", // 立讯精密
            "sz300059", // 东方财富
            "sz300124", // 汇川技术
            "sz002230", // 科大讯飞
            "sz300760", // 迈瑞医疗
            "sz000063", // 中兴通讯
            // 农业
            "sz002714", // 牧原股份

            // ================================================================
            //  ASIA — 港股 (hk)
            // ================================================================
            "hk00700",  // 腾讯控股
            "hk09988",  // 阿里巴巴-SW
            "hk03690",  // 美团-W
            "hk09618",  // 京东集团-SW
            "hk09888",  // 百度集团-SW
            "hk09999",  // 网易-S
            "hk01810",  // 小米集团-W
            "hk02318",  // 中国平安
            "hk00941",  // 中国移动
            "hk00883",  // 中国海洋石油
            "hk00939",  // 建设银行
            "hk01398",  // 工商银行
            "hk03968",  // 招商银行
            "hk00388",  // 香港交易所
            "hk02269",  // 药明生物
            "hk02020",  // 安踏体育
            "hk02331",  // 李宁
            "hk01299",  // 友邦保险
            "hk09961",  // 携程集团-S
            "hk01024",  // 快手-W
            "hk02015",  // 理想汽车-W
            "hk09868",  // 小鹏汽车-W

            // ================================================================
            //  AMERICA — 美股指数+龙头
            // ================================================================
            // 三大指数
            "gb_$dji",  // 道琼斯工业平均
            "gb_$ixic", // 纳斯达克综合
            "gb_$inx",  // 标普500
            "gb_$ndx",  // 纳斯达克100
            // 科技七巨头
            "gb_aapl",  // 苹果
            "gb_msft",  // 微软
            "gb_goog",  // 谷歌(Alphabet)
            "gb_amzn",  // 亚马逊
            "gb_nvda",  // 英伟达
            "gb_tsla",  // 特斯拉
            "gb_meta",  // Meta
            // 半导体
            "gb_amd",   // AMD
            "gb_intc",  // 英特尔
            "gb_qcom",  // 高通
            "gb_avgo",  // 博通
            "gb_txn",   // 德州仪器
            "gb_mu",    // 美光科技
            "gb_lrcx",  // 拉姆研究
            "gb_amat",  // 应用材料
            "gb_arm",   // ARM
            // 软件/云
            "gb_orcl",  // 甲骨文
            "gb_crm",   // Salesforce
            "gb_adbe",  // Adobe
            "gb_shop",  // Shopify
            "gb_snow",  // Snowflake
            "gb_pltr",  // Palantir
            // 互联网/媒体
            "gb_nflx",  // Netflix
            "gb_uber",  // Uber
            "gb_abnb",  // Airbnb
            "gb_coin",  // Coinbase
            "gb_spot",  // Spotify
            // 金融
            "gb_jpm",   // 摩根大通
            "gb_bac",   // 美国银行
            "gb_gs",    // 高盛
            "gb_ms",    // 摩根士丹利
            "gb_brka",  // 伯克希尔哈撒韦B
            "gb_wfc",   // 富国银行
            "gb_c",     // 花旗集团
            "gb_axp",   // 美国运通
            "gb_v",     // Visa
            "gb_ma",    // Mastercard
            "gb_pypl",  // PayPal
            // 消费
            "gb_wmt",   // 沃尔玛
            "gb_cost",  // 好市多
            "gb_nke",   // 耐克
            "gb_sbux",  // 星巴克
            "gb_dis",   // 迪士尼
            "gb_mcd",   // 麦当劳
            "gb_ko",    // 可口可乐
            "gb_pep",   // 百事可乐
            "gb_pg",    // 宝洁
            "gb_hd",    // 家得宝
            // 医药
            "gb_jnj",   // 强生
            "gb_pfe",   // 辉瑞
            "gb_unh",   // 联合健康
            "gb_lly",   // 礼来
            "gb_abt",   // 雅培
            "gb_amgn",  // 安进
            "gb_mrk",   // 默沙东
            // 工业/制造
            "gb_cat",   // 卡特彼勒
            "gb_de",    // 迪尔(强鹿)
            "gb_ge",    // 通用电气
            "gb_rtx",   // 雷神技术
            "gb_ba",    // 波音
            "gb_lmt",   // 洛克希德马丁
            "gb_f",     // 福特
            "gb_gm",    // 通用汽车
            // 能源
            "gb_xom",   // 埃克森美孚
            "gb_cvx",   // 雪佛龙
            "gb_cop",   // 康菲石油
            // 电信
            "gb_t",     // AT&T
            "gb_vz",    // Verizon

            // ================================================================
            //  EUROPE — 欧洲 (美股ADR, Sina gb_ 前缀)
            // ================================================================
            "gb_bp",    // 英国石油 BP(英国)
            "gb_shel",  // 壳牌 Shell(英国/荷兰)
            "gb_tte",   // 道达尔 TotalEnergies(法国)
            "gb_asml",  // 阿斯麦 ASML(荷兰) — 光刻机龙头
            "gb_nvo",   // 诺和诺德 Novo Nordisk(丹麦) — 减肥药龙头
            "gb_azn",   // 阿斯利康 AstraZeneca(英国)
            "gb_nvs",   // 诺华 Novartis(瑞士)
            "gb_rog",   // 罗氏 Roche(瑞士)
            "gb_san",   // 赛诺菲 Sanofi(法国)
            "gb_gsk",   // 葛兰素史克 GSK(英国)
            "gb_sap",   // SAP(德国) — 企业软件龙头
            "gb_hsbc",  // 汇丰控股 HSBC(英国)
            "gb_ul",    // 联合利华 Unilever(英国/荷兰)
            "gb_deo",   // 帝亚吉欧 Diageo(英国)
            "gb_siegy", // 西门子 Siemens(德国) ADR
            "gb_bayry", // 拜耳 Bayer(德国) ADR
            "gb_basfy", // 巴斯夫 BASF(德国) ADR
            "gb_vwagy", // 大众汽车 Volkswagen(德国) ADR
            "gb_stla",  // Stellantis(荷兰)

            // ================================================================
            //  ASIA — 亚洲ADR
            // ================================================================
            "gb_baba",  // 阿里巴巴 Alibaba
            "gb_tson",  // 台积电 TSMC
            "gb_tm",    // 丰田汽车 Toyota
            "gb_sony",  // 索尼 Sony
            "gb_htht",  // 华住集团 H World
            "gb_nio",   // 蔚来 NIO

            // ================================================================
            //  OCEANIA — 澳洲 (仅Sina有ADR覆盖的)
            // ================================================================
            "gb_bhp",   // 必和必拓 BHP
            "gb_rio",   // 力拓 Rio Tinto
            "gb_wds"    // 伍德赛德能源 Woodside
    );

    private static final int BATCH_SIZE = 50;

    @Override
    public int crawl() {
        Long logId = crawlLogHelper.begin(JOB_NAME);
        int total = 0;
        try {
            List<String> codes = loadStockCodes();
            log.info("[{}] 加载股票列表, 共{}只", JOB_NAME, codes.size());

            LocalDate today = LocalDate.now();
            LocalTime now = LocalTime.now();

            for (int i = 0; i < codes.size(); i += BATCH_SIZE) {
                int end = Math.min(i + BATCH_SIZE, codes.size());
                List<String> batch = codes.subList(i, end);
                try {
                    int n = crawlBatch(batch, today, now);
                    total += n;
                } catch (Exception e) {
                    log.error("[{}] 批次 {}-{} 失败: {}", JOB_NAME, i, end, e.getMessage());
                }
            }

            crawlLogHelper.success(logId, total);
            log.info("[{}] 爬取完成, 入库{}条", JOB_NAME, total);
        } catch (Exception e) {
            log.error("[{}] 爬取失败", JOB_NAME, e);
            crawlLogHelper.fail(logId, e.getMessage());
        }
        return total;
    }

    // ========== 批量爬取 ==========

    private int crawlBatch(List<String> codes, LocalDate tradeDate, LocalTime tradeTime) throws java.io.IOException {
        String url = SINA_URL + String.join(",", codes);
        // 新浪 hq.sinajs.cn 返回的是 JavaScript(var hq_str_xxx="数据")，不是HTML
        // 响应编码为 GBK，显式用 GBK 解码防止中文乱码
        byte[] rawBytes = Jsoup.connect(url)
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .header("Referer", "https://finance.sina.com.cn")
                .timeout(15000)
                .ignoreContentType(true)
                .execute()
                .bodyAsBytes();
        String body = new String(rawBytes, "GBK");
        String[] lines = body.split(";");

        log.info("[{}] 批次请求完成, url长度={}, 响应长度={}, 分割行数={}",
                JOB_NAME, url.length(), body.length(), lines.length);
        // 打印前3行诊断
        for (int di = 0; di < Math.min(3, lines.length); di++) {
            String dl = lines[di].trim();
            if (!dl.isEmpty()) {
                log.info("[{}] 响应行[{}]: {}", JOB_NAME, di,
                        dl.length() > 200 ? dl.substring(0, 200) : dl);
            }
        }

        int parseOk = 0, cleanFail = 0, dispatchFail = 0;
        int count = 0;
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) continue;
            try {
                TCrawlData raw = dispatchParse(line, tradeDate, tradeTime);
                if (raw != null) {
                    parseOk++;
                    TCrawlData cleaned = clean(raw);
                    if (cleaned == null) { cleanFail++; continue; }
                    insertCrawlData(cleaned);
                    upsertStockQuote(cleaned);
                    count++;
                } else {
                    dispatchFail++;
                }
            } catch (Exception e) {
                log.debug("[{}] 解析行失败: {}", JOB_NAME, e.getMessage());
            }
        }
        log.info("[{}] 批次解析: 总行={}, dispatch成功={}, clean拒绝={}, dispatch失败={}, 入库={}",
                JOB_NAME, lines.length, parseOk, cleanFail, dispatchFail, count);
        return count;
    }

    // ========== 解析路由 ==========

    /** 根据代码前缀分发到对应的解析方法 */
    private TCrawlData dispatchParse(String line, LocalDate tradeDate, LocalTime tradeTime) {
        int codeStart = line.indexOf("hq_str_");
        if (codeStart < 0) return null;
        codeStart += "hq_str_".length();
        int codeEnd = line.indexOf("=", codeStart);
        if (codeEnd < 0) return null;
        String code = line.substring(codeStart, codeEnd).trim().toLowerCase();

        if (code.startsWith("s_")) {
            return parseCIndexLine(line, code, tradeDate, tradeTime);
        } else if (code.startsWith("hk")) {
            return parseHkLine(line, code, tradeDate, tradeTime);
        } else if (code.startsWith("int_")) {
            return parseIntIndexLine(line, code, tradeDate, tradeTime);
        } else if (code.startsWith("gb_")) {
            return parseGbLine(line, code, tradeDate, tradeTime);
        } else {
            return parseAshareLine(line, code, tradeDate, tradeTime);
        }
    }

    // ========== A股解析 (sh/sz) ==========

    /**
     * A股格式: 名称,今开,昨收,当前价,最高,最低,买一,卖一,成交量,成交额,...
     */
    private TCrawlData parseAshareLine(String line, String code, LocalDate tradeDate, LocalTime tradeTime) {
        String data = extractData(line);
        if (data == null) return null;
        String[] f = data.split(",");
        if (f.length < 10) return null;

        String name = f[0].trim();
        if (name.isEmpty()) return null;

        BigDecimal price = safeDec(f, 3); // 当前价
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) return null;

        TCrawlData d = baseData(code, name, tradeDate, tradeTime);
        d.setCurrentPrice(price);
        d.setOpenPrice(safeDec(f, 1));
        d.setPrevClose(safeDec(f, 2));
        d.setHighPrice(safeDec(f, 4));
        d.setLowPrice(safeDec(f, 5));

        // A股新浪不直接给涨跌额/涨跌幅，自己算
        if (d.getPrevClose() != null && d.getPrevClose().compareTo(BigDecimal.ZERO) > 0) {
            d.setChangeAmount(price.subtract(d.getPrevClose()));
            d.setChangePercent(
                    d.getChangeAmount()
                            .divide(d.getPrevClose(), 6, RoundingMode.HALF_UP)
                            .multiply(new BigDecimal("100"))
                            .setScale(2, RoundingMode.HALF_UP));
        }

        d.setVolume(safeDec(f, 8));
        d.setAmount(safeDec(f, 9));
        return d;
    }

    // ========== 港股解析 (hk) ==========

    /**
     * 港股格式:
     *   [0]英文名, [1]中文名, [2]今开?, [3]昨收?, [4]最高?, [5]最低?,
     *   [6]当前价, [7]涨跌额, [8]涨跌幅, [9]买一, [10]卖一, [11]成交量, ...
     *
     * 港股涨跌额/涨跌幅已由新浪计算好
     */
    private TCrawlData parseHkLine(String line, String code, LocalDate tradeDate, LocalTime tradeTime) {
        String data = extractData(line);
        if (data == null) return null;
        String[] f = data.split(",");
        if (f.length < 9) return null;

        // 中文名在 [1]
        String name = f.length > 1 ? f[1].trim() : f[0].trim();
        if (name.isEmpty()) return null;

        BigDecimal price = safeDec(f, 6); // 当前价
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) return null;

        TCrawlData d = baseData(code, name, tradeDate, tradeTime);
        d.setCurrentPrice(price);
        d.setOpenPrice(safeDec(f, 2));
        d.setPrevClose(safeDec(f, 3));
        d.setHighPrice(safeDec(f, 4));
        d.setLowPrice(safeDec(f, 5));

        // 港股新浪已计算涨跌额/涨跌幅
        d.setChangeAmount(safeDec(f, 7));
        d.setChangePercent(safeDec(f, 8));

        d.setVolume(safeDec(f, 11));
        return d;
    }

    // ========== 国际股解析 (gb_) ==========

    /**
     * 美股/欧股/澳股 (gb_) 格式:
     *   [0]名称, [1]当前价, [2]涨跌幅, [3]日期时间, [4]涨跌额, ...
     *
     * 涨跌额/涨跌幅已由新浪计算好
     */
    private TCrawlData parseGbLine(String line, String code, LocalDate tradeDate, LocalTime tradeTime) {
        String data = extractData(line);
        if (data == null || data.isEmpty()) return null;
        String[] f = data.split(",");
        if (f.length < 5) return null;

        String name = f[0].trim();
        if (name.isEmpty()) return null;

        BigDecimal price = safeDec(f, 1); // 当前价
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) return null;

        TCrawlData d = baseData(code, name, tradeDate, tradeTime);

        // 根据代码细分美洲 vs 欧洲 vs 澳洲
        String market = marketOf(code);
        d.setMarket(market);

        d.setCurrentPrice(price);

        // 新浪已计算涨跌额/涨跌幅，直接取
        d.setChangePercent(safeDec(f, 2));
        d.setChangeAmount(safeDec(f, 4));

        // 尝试提取OHLC（不同股票字段位可能不同，失败不影响）
        d.setHighPrice(safeDec(f, 6));
        d.setLowPrice(safeDec(f, 7));
        d.setVolume(safeDec(f, 10));

        return d;
    }

    // ========== 中国指数解析 (s_) ==========

    /**
     * 中国指数格式 (s_sh000001, s_sz399001 等):
     *   [0]名称, [1]当前价, [2]涨跌额, [3]涨跌幅(%), [4]成交量(手), [5]成交额(万元)
     *
     * 涨跌额/涨跌幅已由新浪计算好
     */
    private TCrawlData parseCIndexLine(String line, String code, LocalDate tradeDate, LocalTime tradeTime) {
        String data = extractData(line);
        if (data == null) return null;
        String[] f = data.split(",");
        if (f.length < 4) return null;

        String name = f[0].trim();
        if (name.isEmpty()) return null;

        BigDecimal price = safeDec(f, 1);
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) return null;

        TCrawlData d = baseData(code, name, tradeDate, tradeTime);
        d.setMarket("ASIA");
        d.setCurrentPrice(price);
        d.setChangeAmount(safeDec(f, 2));
        d.setChangePercent(safeDec(f, 3));
        d.setVolume(safeDec(f, 4));
        d.setAmount(safeDec(f, 5));

        return d;
    }

    // ========== 国际指数解析 (int_) ==========

    /**
     * 国际指数格式 (int_hangseng, int_n225 等):
     *   [0]名称, [1]当前价, [2]涨跌额, [3]涨跌幅(%), [4]日期时间, ...
     */
    private TCrawlData parseIntIndexLine(String line, String code, LocalDate tradeDate, LocalTime tradeTime) {
        String data = extractData(line);
        if (data == null || data.isEmpty()) return null;
        String[] f = data.split(",");
        if (f.length < 4) return null;

        String name = f[0].trim();
        if (name.isEmpty()) return null;

        BigDecimal price = safeDec(f, 1);
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) return null;

        TCrawlData d = baseData(code, name, tradeDate, tradeTime);
        d.setMarket(marketOfIntCode(code));
        d.setCurrentPrice(price);
        d.setChangeAmount(safeDec(f, 2));
        d.setChangePercent(safeDec(f, 3));
        // 尝试取开盘/最高/最低/成交量
        d.setOpenPrice(safeDec(f, 5));
        d.setHighPrice(safeDec(f, 6));
        d.setLowPrice(safeDec(f, 7));
        d.setVolume(safeDec(f, 8));

        return d;
    }

    /** 国际指数代码 → 市场分类 */
    private String marketOfIntCode(String code) {
        if (code == null) return "ASIA";
        code = code.toLowerCase();
        // 恒生/国企/红筹/日经/韩国/台湾 → 亚洲
        if (code.contains("hangseng") || code.contains("hscei") || code.contains("hscci")
                || code.contains("n225") || code.contains("ks11") || code.contains("twii"))
            return "ASIA";
        // 富时/德国/法国 → 欧洲
        if (code.contains("ftse") || code.contains("gdaxi") || code.contains("fchi")
                || code.contains("stoxx"))
            return "EUROPE";
        // 道琼斯/纳斯达克/标普 → 美洲
        if (code.contains("dji") || code.contains("ixic") || code.contains("inx")
                || code.contains("spx") || code.contains("rut"))
            return "AMERICA";
        // 澳洲/新西兰 → 澳洲
        if (code.contains("as51") || code.contains("aord") || code.contains("nz50"))
            return "OCEANIA";
        return "ASIA";
    }

    // ========== 数据清洗 ==========

    private TCrawlData clean(TCrawlData d) {
        if (d.getStockName() != null) {
            // 去掉零宽字符和不换行空格，多个空白合并为一个空格
            d.setStockName(d.getStockName()
                    .replaceAll("[\\u200B\\u00A0]", "")
                    .replaceAll("\\s+", " ")
                    .trim());
        }
        if (d.getStockName() == null || d.getStockName().isEmpty()
                || d.getStockName().matches("^\\d+$")) {
            log.debug("[清洗] 股票名称无效: code={}, name={}", d.getStockCode(), d.getStockName());
            return null;
        }

        BigDecimal price = d.getCurrentPrice();
        if (price == null || price.compareTo(new BigDecimal("0.01")) < 0
                || price.compareTo(new BigDecimal("999999")) > 0) {
            log.debug("[清洗] 当前价异常: code={}, price={}", d.getStockCode(), price);
            return null;
        }

        if (d.getChangePercent() != null) {
            d.setChangePercent(d.getChangePercent().setScale(2, RoundingMode.HALF_UP));
        }
        if (d.getChangeAmount() != null) {
            d.setChangeAmount(d.getChangeAmount().setScale(4, RoundingMode.HALF_UP));
        }

        if (d.getOpenPrice() != null && d.getOpenPrice().compareTo(BigDecimal.ZERO) < 0) d.setOpenPrice(null);
        if (d.getHighPrice() != null && d.getHighPrice().compareTo(BigDecimal.ZERO) < 0) d.setHighPrice(null);
        if (d.getLowPrice()  != null && d.getLowPrice().compareTo(BigDecimal.ZERO) < 0)  d.setLowPrice(null);
        if (d.getPrevClose() != null && d.getPrevClose().compareTo(BigDecimal.ZERO) < 0) d.setPrevClose(null);
        if (d.getVolume() != null && d.getVolume().compareTo(BigDecimal.ZERO) < 0) d.setVolume(null);
        if (d.getAmount() != null && d.getAmount().compareTo(BigDecimal.ZERO) < 0) d.setAmount(null);

        return d;
    }

    // ========== 数据库写入 ==========

    private void insertCrawlData(TCrawlData d) {
        try {
            crawlDataMapper.insert(d);
        } catch (Exception e) {
            log.warn("[{}] 插入分时数据失败: {} {} — {}", JOB_NAME, d.getStockCode(), d.getStockName(), e.getMessage());
        }
    }

    private void upsertStockQuote(TCrawlData d) {
        try {
            LambdaQueryWrapper<TStockQuote> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(TStockQuote::getStockCode, d.getStockCode())
                   .eq(TStockQuote::getTradeDate, d.getTradeDate());
            TStockQuote existing = stockQuoteMapper.selectOne(wrapper);

            if (existing != null) {
                // 更新：保留日内真实的最高/最低/开盘价
                mergeStockQuote(existing, d);
                stockQuoteMapper.updateById(existing);
            } else {
                TStockQuote q = toStockQuote(d);
                stockQuoteMapper.insert(q);
            }
        } catch (Exception e) {
            log.debug("[{}] 更新快照失败: {} {}", JOB_NAME, d.getStockCode(), e.getMessage());
        }
    }

    /**
     * 合并快照：更新最新价/涨跌幅等实时字段，但保留日内真实OHLC
     * - open:  只在首次写入时设置（开盘价不变）
     * - high:  取更大值（日内最高）
     * - low:   取更小值（日内最低）
     * - latestPrice/change/volume: 始终更新为最新值
     */
    private void mergeStockQuote(TStockQuote exist, TCrawlData incoming) {
        // 实时字段 — 始终更新
        exist.setLatestPrice(incoming.getCurrentPrice());
        exist.setChangeAmount(incoming.getChangeAmount());
        exist.setChangePercent(incoming.getChangePercent());
        if (incoming.getVolume() != null) exist.setVolume(incoming.getVolume());
        if (incoming.getAmount() != null) exist.setAmount(incoming.getAmount());
        if (incoming.getStockName() != null) exist.setStockName(incoming.getStockName());

        // OHLC 保护
        // 开盘价：只在第一次写入（已有则不动）
        if (exist.getOpenPrice() == null && incoming.getOpenPrice() != null) {
            exist.setOpenPrice(incoming.getOpenPrice());
        }
        // 最高价：取更大值
        if (incoming.getHighPrice() != null) {
            if (exist.getHighPrice() == null
                    || incoming.getHighPrice().compareTo(exist.getHighPrice()) > 0) {
                exist.setHighPrice(incoming.getHighPrice());
            }
        }
        // 最低价：取更小值
        if (incoming.getLowPrice() != null) {
            if (exist.getLowPrice() == null
                    || incoming.getLowPrice().compareTo(exist.getLowPrice()) < 0) {
                exist.setLowPrice(incoming.getLowPrice());
            }
        }
        // 昨收：已有则不动（当天不变）
        if (exist.getPrevClose() == null && incoming.getPrevClose() != null) {
            exist.setPrevClose(incoming.getPrevClose());
        }
    }

    private TStockQuote toStockQuote(TCrawlData d) {
        TStockQuote q = new TStockQuote();
        q.setStockCode(d.getStockCode());
        q.setStockName(d.getStockName());
        q.setTradeDate(d.getTradeDate());
        q.setLatestPrice(d.getCurrentPrice());
        q.setChangeAmount(d.getChangeAmount());
        q.setChangePercent(d.getChangePercent());
        q.setOpenPrice(d.getOpenPrice());
        q.setHighPrice(d.getHighPrice());
        q.setLowPrice(d.getLowPrice());
        q.setPrevClose(d.getPrevClose());
        q.setVolume(d.getVolume());
        q.setAmount(d.getAmount());
        q.setMarket(d.getMarket());
        q.setSource(d.getSource());
        return q;
    }

    // ========== 辅助方法 ==========

    /** 提取引号内的数据部分 */
    private String extractData(String line) {
        int eq = line.indexOf("=");
        if (eq < 0) return null;
        int s = line.indexOf("\"", eq);
        int e = line.indexOf("\"", s + 1);
        if (s < 0 || e < 0) return null;
        return line.substring(s + 1, e);
    }

    private TCrawlData baseData(String code, String name, LocalDate date, LocalTime time) {
        TCrawlData d = new TCrawlData();
        d.setStockCode(code);
        d.setStockName(name);
        d.setTradeDate(date);
        d.setTradeTime(time);
        d.setMarket(marketOf(code));
        d.setSource("sina");
        return d;
    }

    private BigDecimal safeDec(String[] fields, int index) {
        if (index >= fields.length) return null;
        String s = fields[index].trim();
        if (s.isEmpty() || "--".equals(s)) return null;
        try {
            return new BigDecimal(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 根据股票代码判断市场分类（用于 t_stock_quote.market 字段）
     */
    private String marketOf(String code) {
        if (code == null) return "ASIA";
        code = code.toLowerCase();
        if (code.startsWith("sh") || code.startsWith("sz")) return "ASIA";
        if (code.startsWith("hk"))                        return "ASIA";

        // --- gb_ 按公司所在地细分为 4 类 ---

        // 欧洲: 西欧各国及北欧公司 (含ADR)
        if (code.matches("gb_(bp|shel|tte|asml|nvo|azn|nvs|rog|san|gsk|" +
                "sap|hsbc|ul|deo|siegy|bayry|basfy|vwagy|stla|" +
                "hsba|barc|vod|bti|ulvr|ng|rds|en)"))
            return "EUROPE";

        // 澳洲: 澳大利亚/新西兰公司
        if (code.matches("gb_(bhp|rio|wds|" +
                "wpl|org|sto|s32|apl|tcl|rea|wes|wow|tls|fph)"))
            return "OCEANIA";

        // 亚洲(非中国)ADR: 日/台/印
        if (code.matches("gb_(baba|tson|tm|sony|htht|nio|" +
                "bidu|bili|tme|pdd|jd|ntes|bgne|be|zuk|yy|" +
                "xpev|li|niod|dada|futu|tigr|iq|huya|" +
                "mf|infa|wipro|umc|tsm|chru|asad)"))
            return "ASIA";

        // 剩余 gb_ → 美洲
        if (code.startsWith("gb_")) return "AMERICA";

        return "ASIA";
    }

    private List<String> loadStockCodes() {
        // 始终以 DEFAULT_STOCKS 为基础
        List<String> codes = new ArrayList<>(DEFAULT_STOCKS);
        // 数据库配置可追加额外股票代码（不覆盖默认列表）
        try {
            LambdaQueryWrapper<TSystemConfig> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(TSystemConfig::getConfigKey, "crawl.stocks");
            TSystemConfig config = systemConfigMapper.selectOne(wrapper);
            if (config != null && config.getConfigValue() != null
                    && !config.getConfigValue().trim().isEmpty()) {
                String json = config.getConfigValue().trim();
                for (String part : json.replace("[", "").replace("]", "").split(",")) {
                    String code = part.trim().replace("\"", "").replace("'", "");
                    if (!code.isEmpty() && !codes.contains(code)) {
                        codes.add(code);
                    }
                }
            }
        } catch (Exception e) {
            log.debug("[{}] 读取配置失败，使用默认列表", JOB_NAME);
        }
        return codes;
    }
}
