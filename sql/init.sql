-- ============================================
-- 证券分时数据监控系统 - 数据库初始化脚本
-- 数据库名称: stock_monitor
-- MySQL 8.0 + InnoDB + utf8mb4
-- ============================================

CREATE DATABASE IF NOT EXISTS stock_monitor
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;

USE stock_monitor;

-- ============================================
-- 1. 爬取数据表 - 存储分时行情数据
-- 业务场景: 按股票代码+日期查询分时数据, 按交易日批量查询
-- ============================================
DROP TABLE IF EXISTS t_crawl_data;
CREATE TABLE t_crawl_data (
    id              BIGINT          NOT NULL AUTO_INCREMENT  COMMENT '主键ID',
    stock_code      VARCHAR(16)     NOT NULL                 COMMENT '股票代码',
    stock_name      VARCHAR(64)     DEFAULT NULL             COMMENT '股票名称',
    trade_date      DATE            NOT NULL                 COMMENT '交易日期',
    trade_time      TIME            NOT NULL                 COMMENT '交易时间',
    current_price   DECIMAL(12,4)  DEFAULT NULL             COMMENT '当前价格',
    change_amount   DECIMAL(12,4)  DEFAULT NULL             COMMENT '涨跌额',
    change_percent  DECIMAL(8,4)   DEFAULT NULL             COMMENT '涨跌幅(%)',
    open_price      DECIMAL(12,4)  DEFAULT NULL             COMMENT '今开盘',
    high_price      DECIMAL(12,4)  DEFAULT NULL             COMMENT '最高价',
    low_price       DECIMAL(12,4)  DEFAULT NULL             COMMENT '最低价',
    prev_close      DECIMAL(12,4)  DEFAULT NULL             COMMENT '昨收盘',
    volume          DECIMAL(20,2)  DEFAULT NULL             COMMENT '成交量(手)',
    amount          DECIMAL(20,2)  DEFAULT NULL             COMMENT '成交额(万元)',
    market          VARCHAR(16)    DEFAULT NULL             COMMENT '市场分类',
    source          VARCHAR(32)    DEFAULT 'sina'           COMMENT '数据来源',
    create_time     DATETIME        DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    INDEX idx_stock_date (stock_code, trade_date),
    INDEX idx_trade_date (trade_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='爬取数据表 - 存储分时行情数据';

-- ============================================
-- 2. 爬取日志表 - 记录每次爬虫任务的执行情况
-- 业务场景: 按任务名称查询历史, 按时间范围统计成功率
-- ============================================
DROP TABLE IF EXISTS t_crawl_log;
CREATE TABLE t_crawl_log (
    id              BIGINT          NOT NULL AUTO_INCREMENT  COMMENT '主键ID',
    job_name        VARCHAR(128)    NOT NULL                 COMMENT '任务名称',
    start_time      DATETIME        NOT NULL                 COMMENT '开始时间',
    end_time        DATETIME        DEFAULT NULL             COMMENT '结束时间',
    status          TINYINT         DEFAULT 0                COMMENT '状态: 0-运行中 1-成功 2-失败',
    record_count    INT             DEFAULT 0                COMMENT '采集记录数',
    error_msg       VARCHAR(2000)   DEFAULT NULL             COMMENT '异常信息',
    create_time     DATETIME        DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    INDEX idx_job_name (job_name),
    INDEX idx_status (status),
    INDEX idx_start_time (start_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='爬取日志表 - 记录每次爬虫任务的执行情况';

-- ============================================
-- 3. 任务配置表 - 定时任务调度配置
-- 业务场景: 按状态查询启用的任务, 按任务名唯一查找
-- ============================================
DROP TABLE IF EXISTS t_job_config;
CREATE TABLE t_job_config (
    id              BIGINT          NOT NULL AUTO_INCREMENT  COMMENT '主键ID',
    job_name        VARCHAR(128)    NOT NULL                 COMMENT '任务名称',
    job_group       VARCHAR(128)    DEFAULT 'DEFAULT'        COMMENT '任务分组',
    cron_expression VARCHAR(64)     NOT NULL                 COMMENT 'Cron表达式',
    target_url      VARCHAR(512)    DEFAULT NULL             COMMENT '目标URL',
    status          TINYINT         DEFAULT 1                COMMENT '状态: 0-停用 1-启用',
    description     VARCHAR(512)    DEFAULT NULL             COMMENT '任务描述',
    create_time     DATETIME        DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     DATETIME        DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE INDEX uk_job_name (job_name),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='任务配置表 - 定时任务调度配置';

-- ============================================
-- 4. 新股日历表 - 新股申购/上市信息
-- 业务场景: 按上市日期倒序查询近期新股, 按股票代码查详情
-- ============================================
DROP TABLE IF EXISTS t_new_stock_calendar;
CREATE TABLE t_new_stock_calendar (
    id              BIGINT          NOT NULL AUTO_INCREMENT  COMMENT '主键ID',
    stock_code      VARCHAR(16)     NOT NULL                 COMMENT '股票代码',
    stock_name      VARCHAR(64)     NOT NULL                 COMMENT '股票名称',
    ipo_date        DATE            DEFAULT NULL             COMMENT '申购日期',
    listing_date    DATE            DEFAULT NULL             COMMENT '上市日期',
    issue_price     DECIMAL(12,4)  DEFAULT NULL             COMMENT '发行价格',
    issue_pe        DECIMAL(10,4)  DEFAULT NULL             COMMENT '发行市盈率',
    industry        VARCHAR(64)     DEFAULT NULL             COMMENT '所属行业',
    market          VARCHAR(16)     DEFAULT NULL             COMMENT '市场: SH-上海 SZ-深圳',
    status          TINYINT         DEFAULT 0                COMMENT '状态: 0-待申购 1-已申购 2-已上市',
    create_time     DATETIME        DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE INDEX uk_stock_code (stock_code),
    INDEX idx_listing_date (listing_date),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='新股日历表 - 新股申购/上市信息';

-- ============================================
-- 5. 证券新闻表 - 存储财经新闻/快讯
-- 业务场景: 按发布时间倒序分页查询(WebSocket推送最新), 按股票代码关联查询
-- ============================================
DROP TABLE IF EXISTS t_security_news;
CREATE TABLE t_security_news (
    id              BIGINT          NOT NULL AUTO_INCREMENT  COMMENT '主键ID(自增,用于WebSocket增量推送)',
    title           VARCHAR(512)    NOT NULL                 COMMENT '新闻标题',
    content         LONGTEXT        DEFAULT NULL             COMMENT '新闻内容',
    source          VARCHAR(128)    DEFAULT NULL             COMMENT '来源',
    news_date       DATE            NOT NULL                 COMMENT '新闻日期',
    news_type       VARCHAR(32)     DEFAULT NULL             COMMENT '新闻类型: info-信息 tip-提示',
    stock_code      VARCHAR(16)     DEFAULT NULL             COMMENT '关联股票代码',
    stock_name      VARCHAR(64)     DEFAULT NULL             COMMENT '关联股票名称',
    url             VARCHAR(512)    DEFAULT NULL             COMMENT '原文链接',
    create_time     DATETIME        DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    INDEX idx_news_date (news_date),
    INDEX idx_create_time (create_time),
    INDEX idx_stock_code (stock_code),
    INDEX idx_news_type (news_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='证券新闻表 - 存储财经新闻/快讯';

-- ============================================
-- 6. 沪深港通趋势表 - 北向/南向资金流向
-- 业务场景: 按日期+方向+市场查询, 按日期范围统计净流入趋势
-- ============================================
DROP TABLE IF EXISTS t_hsgt_trend;
CREATE TABLE t_hsgt_trend (
    id              BIGINT          NOT NULL AUTO_INCREMENT  COMMENT '主键ID',
    trade_date      DATE            NOT NULL                 COMMENT '交易日期',
    direction       VARCHAR(16)     NOT NULL                 COMMENT '方向: N-北向 S-南向',
    market          VARCHAR(16)     DEFAULT NULL             COMMENT '市场: SH-沪市 SZ-深市',
    net_inflow      DECIMAL(16,4)  DEFAULT NULL             COMMENT '净流入(亿元)',
    balance         DECIMAL(16,4)  DEFAULT NULL             COMMENT '余额(亿元)',
    create_time     DATETIME        DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE INDEX uk_date_dir_mkt (trade_date, direction, market),
    INDEX idx_trade_date (trade_date),
    INDEX idx_direction_market (direction, market)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='沪深港通趋势表 - 北向/南向资金流向';

-- ============================================
-- 7. 板块资金流向表 - 行业板块资金净流入流出
-- 业务场景: 按板块代码+日期查询, 按日期查询涨幅前N板块
-- ============================================
DROP TABLE IF EXISTS t_sector_capital_flow;
CREATE TABLE t_sector_capital_flow (
    id                      BIGINT          NOT NULL AUTO_INCREMENT  COMMENT '主键ID',
    sector_code             VARCHAR(32)     NOT NULL                 COMMENT '板块代码',
    sector_name             VARCHAR(64)     NOT NULL                 COMMENT '板块名称',
    trade_date              DATE            NOT NULL                 COMMENT '交易日期',
    main_net_inflow         DECIMAL(16,4)  DEFAULT NULL             COMMENT '主力净流入(亿元)',
    super_large_net_inflow  DECIMAL(16,4)  DEFAULT NULL             COMMENT '超大单净流入(亿元)',
    large_net_inflow        DECIMAL(16,4)  DEFAULT NULL             COMMENT '大单净流入(亿元)',
    medium_net_inflow       DECIMAL(16,4)  DEFAULT NULL             COMMENT '中单净流入(亿元)',
    small_net_inflow        DECIMAL(16,4)  DEFAULT NULL             COMMENT '小单净流入(亿元)',
    change_percent          DECIMAL(8,4)   DEFAULT NULL             COMMENT '当日涨跌幅(%)',
    create_time             DATETIME        DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE INDEX uk_sector_date (sector_code, trade_date),
    INDEX idx_trade_date (trade_date),
    INDEX idx_change_percent (change_percent)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='板块资金流向表 - 行业板块资金净流入流出';

-- ============================================
-- 8. 系统配置表 - 系统参数键值对配置
-- 业务场景: 按config_key唯一查询, 按config_type分组查询
-- ============================================
DROP TABLE IF EXISTS t_system_config;
CREATE TABLE t_system_config (
    id              BIGINT          NOT NULL AUTO_INCREMENT  COMMENT '主键ID',
    config_key      VARCHAR(128)    NOT NULL                 COMMENT '配置键',
    config_value    VARCHAR(1024)   NOT NULL                 COMMENT '配置值',
    config_type     VARCHAR(32)     DEFAULT 'STRING'         COMMENT '配置类型: STRING/NUMBER/BOOLEAN/JSON',
    description     VARCHAR(512)    DEFAULT NULL             COMMENT '配置说明',
    create_time     DATETIME        DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     DATETIME        DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE INDEX uk_config_key (config_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='系统配置表 - 系统参数键值对配置';

-- ============================================
-- 9. 股票行情表 - 存储个股/指数实时行情快照，用于页面展示
-- 业务场景: 按市场筛选行情列表, 按代码查询最新行情, 每日快照upsert
-- ============================================
DROP TABLE IF EXISTS t_stock_quote;
CREATE TABLE t_stock_quote (
    id              BIGINT          NOT NULL AUTO_INCREMENT  COMMENT '主键ID',
    stock_code      VARCHAR(32)     NOT NULL                 COMMENT '股票/指数代码(如s_sh000001)',
    stock_name      VARCHAR(128)    NOT NULL                 COMMENT '股票/指数名称(如上证指数)',
    trade_date      DATE            NOT NULL                 COMMENT '交易日期',
    latest_price    DECIMAL(14,4)  DEFAULT NULL             COMMENT '最新价(当前价)',
    change_amount   DECIMAL(14,4)  DEFAULT NULL             COMMENT '涨跌额',
    change_percent  DECIMAL(8,4)   DEFAULT NULL             COMMENT '涨跌幅(%)',
    open_price      DECIMAL(14,4)  DEFAULT NULL             COMMENT '今开盘',
    high_price      DECIMAL(14,4)  DEFAULT NULL             COMMENT '最高价',
    low_price       DECIMAL(14,4)  DEFAULT NULL             COMMENT '最低价',
    prev_close      DECIMAL(14,4)  DEFAULT NULL             COMMENT '昨收盘',
    volume          DECIMAL(20,2)  DEFAULT NULL             COMMENT '成交量',
    amount          DECIMAL(20,2)  DEFAULT NULL             COMMENT '成交额',
    turnover_rate   DECIMAL(8,4)   DEFAULT NULL             COMMENT '换手率(%)',
    amplitude       DECIMAL(8,4)   DEFAULT NULL             COMMENT '振幅(%)',
    market          VARCHAR(16)    DEFAULT NULL             COMMENT '市场分类: ASIA/EUROPE/AMERICA/OCEANIA',
    source          VARCHAR(32)    DEFAULT 'sina'           COMMENT '数据来源: sina/eastmoney',
    create_time     DATETIME       DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     DATETIME       DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE INDEX uk_code_date (stock_code, trade_date),
    INDEX idx_market (market),
    INDEX idx_update_time (update_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='股票行情表 - 存储个股/指数实时行情快照';

-- ============================================
-- 测试数据 INSERT
-- ============================================

-- 爬取数据表测试数据
INSERT INTO t_crawl_data (stock_code, stock_name, trade_date, trade_time, current_price, change_percent, volume, amount) VALUES
('sh600519', '贵州茅台', CURDATE(), '09:30:00', 1820.5000, 0.35, 12500.00, 2275.63),
('sh600519', '贵州茅台', CURDATE(), '10:00:00', 1823.0000, 0.48, 25800.00, 4700.34),
('sz000858', '五粮液',   CURDATE(), '09:30:00',  156.8000, 0.28,  8900.00,  139.52),
('sz000858', '五粮液',   CURDATE(), '10:00:00',  157.2000, 0.53, 18200.00,  286.10),
('sh601398', '工商银行', CURDATE(), '09:30:00',    5.3200, 0.19, 56000.00,  297.92),
('sz300750', '宁德时代', CURDATE(), '09:30:00',  198.5000, 1.25, 35800.00,  710.63);

-- 爬取日志表测试数据
INSERT INTO t_crawl_log (job_name, start_time, end_time, status, record_count, error_msg) VALUES
('CrawlerSecurityNews',      '2026-05-29 09:30:00', '2026-05-29 09:30:12', 1, 25, NULL),
('CrawlerHsgtTrend',         '2026-05-29 09:30:00', '2026-05-29 09:30:03', 1, 4, NULL),
('CrawlerSectorCapitalFlow', '2026-05-29 09:30:00', '2026-05-29 09:30:08', 1, 10, NULL),
('CrawlerNewStockCalendar',  '2026-05-29 09:30:00', '2026-05-29 09:30:06', 1, 3, NULL),
('CrawlerStockQuote',      '2026-05-29 09:30:00', '2026-05-29 09:30:02', 2, 0, 'Connection timeout');

-- 任务配置表测试数据
-- XXL-Job 任务配置 (xxl_job_handler 对应 @XxlJob 注解的 value)
INSERT INTO t_job_config (job_name, job_group, cron_expression, target_url, status, description) VALUES
('crawlNewStockJob',          'XXL-JOB', '0 0 2 * * ?',               'https://vip.stock.finance.sina.com.cn/corp/go.php/vRPD_NewStockIssue/page/1.phtml', 1, '[XXL-Job] 每日凌晨2点爬取新股日历'),
('crawlNewsJob',              'XXL-JOB', '0 */1 * * * ?',             'https://kuaixun.eastmoney.com',                   1, '[XXL-Job] 每1分钟爬取证券快讯'),
('crawlHsgtJob',              'XXL-JOB', '0 0/10 9-16 * * MON-FRI ?','https://data.eastmoney.com/hsgt/hsgtV2.html',    1, '[XXL-Job] 每10分钟爬取港股通动向'),
('crawlSectorFlowJob',        'XXL-JOB', '0 0/5 9-15 * * MON-FRI ?', 'https://data.eastmoney.com/bkzj/',               1, '[XXL-Job] 每5分钟爬取板块资金流'),
('crawlStockQuoteJob',        'XXL-JOB', '0 */1 9-15 * * MON-FRI ?', 'https://hq.sinajs.cn/list=',                    1, '[XXL-Job] 每分钟爬取个股实时行情'),
('crawlGenericJob',           'XXL-JOB', '0 */10 * * * * ?',         '',                                                1, '[XXL-Job] 每10分钟执行通用爬虫规则');

-- 新股日历表测试数据
INSERT INTO t_new_stock_calendar (stock_code, stock_name, ipo_date, listing_date, issue_price, issue_pe, industry, market, status) VALUES
('sh688xxx', '某科技股份', '2026-05-25', '2026-06-02', 28.80, 45.60, '半导体',  'SH', 2),
('sz301xxx', '某生物医药', '2026-05-28', '2026-06-05', 35.20, 52.30, '生物医药', 'SZ', 2),
('sh688yyy', '某新能源',   '2026-06-01', '2026-06-08', 42.00, 68.00, '新能源',   'SH', 1);

-- 证券新闻表测试数据
INSERT INTO t_security_news (title, content, source, news_date, news_type, stock_code, stock_name, url) VALUES
('央行开展2000亿元MLF操作 利率保持不变', '中国人民银行今日开展2000亿元中期借贷便利(MLF)操作...', '央行网站', CURDATE(), 'info', NULL, NULL, 'https://xxx.com/1'),
('茅台集团2025年营收突破1800亿元', '贵州茅台发布2025年年报，实现营业收入1803.26亿元...', '证券时报', CURDATE(), 'info', 'sh600519', '贵州茅台', 'https://xxx.com/2'),
('【提示】沪深两市成交额突破1万亿元', NULL, '东方财富', CURDATE(), 'tip', NULL, NULL, 'https://xxx.com/3');

-- 港股通趋势表测试数据
INSERT INTO t_hsgt_trend (trade_date, direction, market, net_inflow, balance) VALUES
(CURDATE(), 'N', 'SH', 28.56, 491.44),
(CURDATE(), 'N', 'SZ', 15.32, 504.68),
(CURDATE(), 'S', 'SH', -5.20, 415.20),
(CURDATE(), 'S', 'SZ', 8.75,  411.25);

-- 板块资金流向表测试数据
INSERT INTO t_sector_capital_flow (sector_code, sector_name, trade_date, main_net_inflow, super_large_net_inflow, large_net_inflow, medium_net_inflow, small_net_inflow, change_percent) VALUES
('BK0001', '半导体',       CURDATE(), 15.80, 8.50,  7.30,  -5.20, -10.60, 2.35),
('BK0002', '新能源',       CURDATE(), 12.30, 6.80,  5.50,  -4.10,  -8.20, 1.85),
('BK0003', '生物医药',     CURDATE(),  8.60, 4.20,  4.40,  -3.00,  -5.60, 1.50),
('BK0004', '人工智能',     CURDATE(), 10.50, 5.80,  4.70,  -3.80,  -6.70, 2.10),
('BK0005', '银行',         CURDATE(), -3.20, -2.00, -1.20, 1.50,   1.70, -0.85),
('BK0006', '房地产',       CURDATE(), -5.60, -3.50, -2.10, 2.80,   2.80, -1.20),
('BK0007', '煤炭开采',     CURDATE(), -2.80, -1.60, -1.20, 1.20,   1.60, -0.65),
('BK0008', '石油石化',     CURDATE(), -1.50, -0.80, -0.70, 0.80,   0.70, -0.45);

-- 系统配置表测试数据
INSERT INTO t_system_config (config_key, config_value, config_type, description) VALUES
('crawl.timeout.seconds',      '30',        'NUMBER',   '爬虫请求超时时间(秒)'),
('crawl.user_agent',           'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36', 'STRING', '爬虫User-Agent'),
('crawl.retry.times',          '3',         'NUMBER',   '爬虫失败重试次数'),
('news.websocket.enabled',     'true',      'BOOLEAN',  'WebSocket新闻推送开关'),
('data.clean.retention.days',  '90',        'NUMBER',   '数据保留天数'),
('system.maintenance.mode',    'false',     'BOOLEAN',  '系统维护模式'),

-- 爬虫股票列表配置（JSON数组，新增股票代码在此添加即可）
('crawl.stocks', '["s_sh000001","s_sz399001","s_sz399005","s_sz399006","s_sh000300","s_sh000016","s_sh000905","s_sh000688","hkHSI","hkHSCEI","hkHSCCI","gb_$dji","gb_$ixic","gb_$inx","gb_$ndx","sh600519","sh600036","sh601318","sz000001","sz000858","sz300750","hk00700","hk09988","hk03690","gb_aapl","gb_msft","gb_goog","gb_nvda","gb_amzn","gb_tsla","gb_meta","gb_bhp","gb_rio"]', 'JSON', '爬虫股票/指数代码列表'),

-- 股票行情表测试数据
INSERT INTO t_stock_quote (stock_code, stock_name, trade_date, latest_price, change_amount, change_percent, open_price, high_price, low_price, prev_close, volume, amount, market, source) VALUES
-- 亚洲指数
('s_sh000001', '上证指数',     CURDATE(), 3268.50, 18.50,  0.57, 3250.00, 3275.30, 3245.60, 3250.00, 185000000.00, 3800.50, 'ASIA', 'sina'),
('s_sz399001', '深证成指',     CURDATE(), 11120.30, 70.30,  0.64, 11050.00, 11150.80, 11030.20, 11050.00, 220000000.00, 5200.70, 'ASIA', 'sina'),
('s_sz399006', '创业板指',     CURDATE(), 2295.40, 15.40,  0.68, 2280.00, 2300.10, 2275.80, 2280.00, 85000000.00,  1600.30, 'ASIA', 'sina'),
('s_sh000688', '科创50',       CURDATE(), 1088.20, 8.20,   0.76, 1080.00, 1092.50, 1078.30, 1080.00, 35000000.00,  680.50,  'ASIA', 'sina'),
('s_sh000300', '沪深300',      CURDATE(), 4832.51, 30.90,  0.64, 4801.61, 4845.32, 4798.16, 4801.61, 30120000.00,  3012.00, 'ASIA', 'sina'),
('s_sh000016', '上证50',       CURDATE(), 3215.82, 18.27,  0.57, 3197.55, 3220.41, 3192.65, 3197.55, 8920000.00,   892.00,  'ASIA', 'sina'),
('s_sh000905', '中证500',      CURDATE(), 6782.19, 45.63,  0.68, 6736.56, 6798.72, 6728.44, 6736.56, 20450000.00,  2045.00, 'ASIA', 'sina'),
('hkHSI',       '恒生指数',     CURDATE(), 25568.18, 152.49, 0.60, 25415.69, 25612.35, 25401.72, 25415.69, 12890000.00, 1289.00, 'ASIA', 'sina'),
('hkHSCEI',     '国企指数',     CURDATE(), 9033.29,  96.00,  1.07, 8937.29,  9050.41,  8930.55,  8937.29,  4520000.00,  452.00,  'ASIA', 'sina'),
-- 全球指数
('gb_$dji',     '道琼斯',       CURDATE(), 35213.18, 170.52, 0.49, 35042.66, 35258.70, 35028.66, 35042.66, 380000000,   3800.00, 'AMERICA', 'sina'),
('gb_$ixic',    '纳斯达克',     CURDATE(), 15042.86, 89.34,  0.60, 14953.52, 15065.20, 14940.52, 14953.52, 1800000000, 18000.00, 'AMERICA', 'sina'),
('gb_$inx',     '标普500',     CURDATE(), 4479.53,  22.68,  0.51, 4456.85,  4485.21,  4453.85,  4456.85,  2200000000, 22000.00, 'AMERICA', 'sina'),
-- A股个股
('sh600519',    '贵州茅台',     CURDATE(), 1823.00,  6.50,   0.36, 1816.50,  1828.00,  1812.00,  1816.50,  25800.00,   4700.34, 'ASIA', 'sina'),
('sz000858',    '五粮液',      CURDATE(), 157.20,   0.80,   0.51, 156.40,   158.00,   155.80,   156.40,   18200.00,   286.10,  'ASIA', 'sina'),
('sz300750',    '宁德时代',     CURDATE(), 198.50,   2.45,   1.25, 196.05,   200.20,   195.30,   196.05,   35800.00,   710.63,  'ASIA', 'sina');