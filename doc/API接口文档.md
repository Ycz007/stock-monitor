# 证券分时数据监控系统 - API 接口文档

**文档修订记录：**

| 日期       | 版本号   | 修订说明       | 修订人 |
| ---------- | -------- | -------------- | ------ |
| 2026-05-30 | 1.0.0.0  | 创建接口说明   | Dev    |

[TOC]

---

## 1. ChinaIndexController - 中国指数控制层

### 1.1. 概述

- 类路径：`com.stockmonitor.smsys.controller.ChinaIndexController`
- 请求路径：`/api/index`

### 1.2. 获取中国指数列表

| 标题     | 内容                                              |
| -------- | ------------------------------------------------- |
| 简要描述 | 获取中国指数列表，支持分页，按更新时间倒序         |
| 请求URL  | /api/index/china                                  |
| 请求方式 | GET                                               |
| 结果对象 | Result\<PageResult\<TChinaIndex\>\>               |

**参数**

| 参数名 | 必选 | 类型 | 说明               |
| ------ | ---- | ---- | ------------------ |
| page   | 否   | int  | 页码（默认1）      |
| size   | 否   | int  | 每页条数（默认10） |

**返回示例**

```json
{
    "code": 200,
    "msg": "success",
    "data": {
        "total": 4,
        "pages": 1,
        "current": 1,
        "size": 10,
        "records": [
            {
                "id": 4,
                "indexCode": "sh000688",
                "indexName": "科创50",
                "tradeDate": "2026-05-30",
                "openPrice": 1080.0000,
                "closePrice": 1088.2000,
                "highPrice": 1092.5000,
                "lowPrice": 1078.3000,
                "volume": 35000000.00,
                "amount": 680.50,
                "changePercent": 0.7600,
                "createTime": "2026-05-30T10:00:00"
            },
            {
                "id": 3,
                "indexCode": "sz399006",
                "indexName": "创业板指",
                "tradeDate": "2026-05-30",
                "openPrice": 2280.0000,
                "closePrice": 2295.4000,
                "highPrice": 2300.1000,
                "lowPrice": 2275.8000,
                "volume": 85000000.00,
                "amount": 1600.30,
                "changePercent": 0.6800,
                "createTime": "2026-05-30T10:00:00"
            }
        ]
    }
}
```

**返回参数说明**

| 参数名                  | 类型           | 说明                        |
| ----------------------- | -------------- | --------------------------- |
| code                    | int            | 状态码: 200-成功            |
| msg                     | String         | 提示信息                    |
| data                    | Object         | 分页数据                    |
| data.total              | long           | 总记录数                    |
| data.pages              | long           | 总页数                      |
| data.current            | long           | 当前页码                    |
| data.size               | long           | 每页条数                    |
| data.records            | Array          | 记录列表                    |
| data.records[].indexCode    | String     | 指数代码(如sh000001)       |
| data.records[].indexName    | String     | 指数名称(如上证指数)        |
| data.records[].tradeDate    | Date       | 交易日期                    |
| data.records[].openPrice    | BigDecimal | 开盘价                      |
| data.records[].closePrice   | BigDecimal | 收盘价(最新价)              |
| data.records[].highPrice    | BigDecimal | 最高价                      |
| data.records[].lowPrice     | BigDecimal | 最低价                      |
| data.records[].volume       | BigDecimal | 成交量(手)                  |
| data.records[].amount       | BigDecimal | 成交额(亿元)                |
| data.records[].changePercent| BigDecimal | 涨跌幅(%)                   |

**业务逻辑**

- 调用 `ChinaIndexService.page` 分页查询 `t_china_index` 表
- 排序: 按 `create_time` 降序
- 返回分页结果 `PageResult<TChinaIndex>`

---

## 2. NewStockController - 新股日历控制层

### 2.1. 概述

- 类路径：`com.stockmonitor.smsys.controller.NewStockController`
- 请求路径：`/api/calendar`

### 2.2. 获取新股日历列表

| 标题     | 内容                                              |
| -------- | ------------------------------------------------- |
| 简要描述 | 获取新股日历列表，支持分页，按上市日期倒序         |
| 请求URL  | /api/calendar/newstock                            |
| 请求方式 | GET                                               |
| 结果对象 | Result\<PageResult\<TNewStockCalendar\>\>         |

**参数**

| 参数名 | 必选 | 类型 | 说明               |
| ------ | ---- | ---- | ------------------ |
| page   | 否   | int  | 页码（默认1）      |
| size   | 否   | int  | 每页条数（默认10） |

**返回示例**

```json
{
    "code": 200,
    "msg": "success",
    "data": {
        "total": 3,
        "pages": 1,
        "current": 1,
        "size": 10,
        "records": [
            {
                "id": 3,
                "stockCode": "sh688yyy",
                "stockName": "某新能源",
                "ipoDate": "2026-06-01",
                "listingDate": "2026-06-08",
                "issuePrice": 42.0000,
                "issuePe": 68.0000,
                "industry": "新能源",
                "market": "SH",
                "status": 1,
                "createTime": "2026-05-30T10:00:00"
            },
            {
                "id": 2,
                "stockCode": "sz301xxx",
                "stockName": "某生物医药",
                "ipoDate": "2026-05-28",
                "listingDate": "2026-06-05",
                "issuePrice": 35.2000,
                "issuePe": 52.3000,
                "industry": "生物医药",
                "market": "SZ",
                "status": 2,
                "createTime": "2026-05-30T10:00:00"
            }
        ]
    }
}
```

**返回参数说明**

| 参数名                  | 类型       | 说明                                    |
| ----------------------- | ---------- | --------------------------------------- |
| data.records[].stockCode    | String     | 股票代码                              |
| data.records[].stockName    | String     | 股票名称                              |
| data.records[].ipoDate      | Date       | 申购日期                              |
| data.records[].listingDate  | Date       | 上市日期                              |
| data.records[].issuePrice   | BigDecimal | 发行价格                              |
| data.records[].issuePe      | BigDecimal | 发行市盈率                            |
| data.records[].industry     | String     | 所属行业                              |
| data.records[].market       | String     | 市场: SH-上海 SZ-深圳                 |
| data.records[].status       | int        | 状态: 0-待申购 1-已申购 2-已上市      |

**业务逻辑**

- 调用 `NewStockService.page` 分页查询 `t_new_stock_calendar` 表
- 排序: 按 `listing_date` 降序
- 返回分页结果

---

## 3. SecurityNewsController - 证券快讯控制层

### 3.1. 概述

- 类路径：`com.stockmonitor.smsys.controller.SecurityNewsController`
- 请求路径：`/api/news`

### 3.2. 获取证券快讯列表

| 标题     | 内容                                              |
| -------- | ------------------------------------------------- |
| 简要描述 | 获取证券快讯列表，分页，最新消息在顶部             |
| 请求URL  | /api/news/express                                 |
| 请求方式 | GET                                               |
| 结果对象 | Result\<PageResult\<TSecurityNews\>\>             |

**参数**

| 参数名 | 必选 | 类型 | 说明               |
| ------ | ---- | ---- | ------------------ |
| page   | 否   | int  | 页码（默认1）      |
| size   | 否   | int  | 每页条数（默认10） |

**返回示例**

```json
{
    "code": 200,
    "msg": "success",
    "data": {
        "total": 3,
        "pages": 1,
        "current": 1,
        "size": 10,
        "records": [
            {
                "id": 3,
                "title": "【提示】沪深两市成交额突破1万亿元",
                "content": null,
                "source": "东方财富",
                "newsDate": "2026-05-30",
                "newsType": "tip",
                "stockCode": null,
                "stockName": null,
                "url": "https://xxx.com/3",
                "createTime": "2026-05-30T10:00:00"
            },
            {
                "id": 2,
                "title": "茅台集团2025年营收突破1800亿元",
                "content": "贵州茅台发布2025年年报...",
                "source": "证券时报",
                "newsDate": "2026-05-30",
                "newsType": "info",
                "stockCode": "sh600519",
                "stockName": "贵州茅台",
                "url": "https://xxx.com/2",
                "createTime": "2026-05-30T10:00:00"
            }
        ]
    }
}
```

**返回参数说明**

| 参数名                  | 类型   | 说明                                          |
| ----------------------- | ------ | --------------------------------------------- |
| data.records[].id          | Long   | 主键ID（自增，用于WebSocket增量推送）         |
| data.records[].title       | String | 新闻标题                                      |
| data.records[].content     | String | 新闻内容（可能为null）                        |
| data.records[].source      | String | 来源                                          |
| data.records[].newsDate    | Date   | 新闻日期                                      |
| data.records[].newsType    | String | 类型: info-信息 tip-提示                      |
| data.records[].stockCode   | String | 关联股票代码                                  |
| data.records[].stockName   | String | 关联股票名称                                  |
| data.records[].url         | String | 原文链接                                      |

**业务逻辑**

- 调用 `SecurityNewsService.page` 分页查询 `t_security_news` 表
- 排序: 按 `create_time` 降序
- 返回分页结果

### 3.3. 标记快讯已读

| 标题     | 内容                                              |
| -------- | ------------------------------------------------- |
| 简要描述 | 标记指定快讯为已读                                |
| 请求URL  | /api/news/read/{id}                               |
| 请求方式 | POST                                              |
| 结果对象 | Result\<Void\>                                    |

**参数**

| 参数名 | 必选 | 类型   | 说明    |
| ------ | ---- | ------ | ------- |
| id     | 是   | Long   | 快讯ID  |

**返回示例**

```json
{
    "code": 200,
    "msg": "success",
    "data": null
}
```

**业务逻辑**

- 根据id查询 `t_security_news` 记录是否存在
- 存在则返回成功（可扩展更新已读状态字段）

---

## 4. HsgtController - 沪深港通控制层

### 4.1. 概述

- 类路径：`com.stockmonitor.smsys.controller.HsgtController`
- 请求路径：`/api/hsgt`

### 4.2. 获取港股通当日详情

| 标题     | 内容                                              |
| -------- | ------------------------------------------------- |
| 简要描述 | 获取港股通当日成交总额和净买额（用于柱状图展示）   |
| 请求URL  | /api/hsgt/detail                                  |
| 请求方式 | GET                                               |
| 结果对象 | Result\<List\<THsgtTrend\>\>                      |

**参数**

无

**返回示例**

```json
{
    "code": 200,
    "msg": "success",
    "data": [
        {
            "id": 1,
            "tradeDate": "2026-05-30",
            "direction": "N",
            "market": "SH",
            "netInflow": 28.5600,
            "balance": 491.4400,
            "createTime": "2026-05-30T10:00:00"
        },
        {
            "id": 2,
            "tradeDate": "2026-05-30",
            "direction": "N",
            "market": "SZ",
            "netInflow": 15.3200,
            "balance": 504.6800,
            "createTime": "2026-05-30T10:00:00"
        },
        {
            "id": 3,
            "tradeDate": "2026-05-30",
            "direction": "S",
            "market": "SH",
            "netInflow": -5.2000,
            "balance": 415.2000,
            "createTime": "2026-05-30T10:00:00"
        },
        {
            "id": 4,
            "tradeDate": "2026-05-30",
            "direction": "S",
            "market": "SZ",
            "netInflow": 8.7500,
            "balance": 411.2500,
            "createTime": "2026-05-30T10:00:00"
        }
    ]
}
```

**返回参数说明**

| 参数名          | 类型       | 说明                                    |
| --------------- | ---------- | --------------------------------------- |
| data[].tradeDate    | Date       | 交易日期                              |
| data[].direction    | String     | 方向: N-北向 S-南向                   |
| data[].market       | String     | 市场: SH-沪市 SZ-深市                 |
| data[].netInflow    | BigDecimal | 净流入(亿元)                          |
| data[].balance      | BigDecimal | 余额(亿元)                            |

**业务逻辑**

- 调用 `HsgtService.todayDetail` 查询当日 `t_hsgt_trend` 数据
- 查询条件: `trade_date = 今天`
- 排序: `direction` ASC, `market` ASC
- 返回4条记录: 北向沪市、北向深市、南向沪市、南向深市

---

## 5. SectorFlowController - 板块资金流控制层

### 5.1. 概述

- 类路径：`com.stockmonitor.smsys.controller.SectorFlowController`
- 请求路径：`/api/sector`

### 5.2. 获取板块资金流Top

| 标题     | 内容                                                  |
| -------- | ----------------------------------------------------- |
| 简要描述 | 获取板块资金流，分别返回涨幅Top5和跌幅Top5             |
| 请求URL  | /api/sector/flow                                      |
| 请求方式 | GET                                                   |
| 结果对象 | Result\<Map\<String, List\<TSectorCapitalFlow\>\>\>   |

**参数**

无

**返回示例**

```json
{
    "code": 200,
    "msg": "success",
    "data": {
        "topUp": [
            {
                "id": 1,
                "sectorCode": "BK0001",
                "sectorName": "半导体",
                "tradeDate": "2026-05-30",
                "mainNetInflow": 15.8000,
                "superLargeNetInflow": 8.5000,
                "largeNetInflow": 7.3000,
                "mediumNetInflow": -5.2000,
                "smallNetInflow": -10.6000,
                "changePercent": 2.3500,
                "createTime": "2026-05-30T10:00:00"
            }
        ],
        "topDown": [
            {
                "id": 6,
                "sectorCode": "BK0006",
                "sectorName": "房地产",
                "tradeDate": "2026-05-30",
                "mainNetInflow": -5.6000,
                "superLargeNetInflow": -3.5000,
                "largeNetInflow": -2.1000,
                "mediumNetInflow": 2.8000,
                "smallNetInflow": 2.8000,
                "changePercent": -1.2000,
                "createTime": "2026-05-30T10:00:00"
            }
        ]
    }
}
```

**返回参数说明**

| 参数名                            | 类型       | 说明                      |
| --------------------------------- | ---------- | ------------------------- |
| data.topUp                        | Array      | 涨幅Top5（降序）          |
| data.topDown                      | Array      | 跌幅Top5（升序）          |
| data.topUp[].sectorCode           | String     | 板块代码                  |
| data.topUp[].sectorName           | String     | 板块名称                  |
| data.topUp[].mainNetInflow        | BigDecimal | 主力净流入(亿元)          |
| data.topUp[].superLargeNetInflow  | BigDecimal | 超大单净流入(亿元)        |
| data.topUp[].largeNetInflow       | BigDecimal | 大单净流入(亿元)          |
| data.topUp[].mediumNetInflow      | BigDecimal | 中单净流入(亿元)          |
| data.topUp[].smallNetInflow       | BigDecimal | 小单净流入(亿元)          |
| data.topUp[].changePercent        | BigDecimal | 当日涨跌幅(%)             |

**业务逻辑**

- 调用 `SectorFlowService.todayTop` 查询 `t_sector_capital_flow` 表
- `topUp`: `trade_date = 今天` AND `change_percent >= 0` ORDER BY `change_percent` DESC LIMIT 5
- `topDown`: `trade_date = 今天` AND `change_percent < 0` ORDER BY `change_percent` ASC LIMIT 5

---

## 6. 通用返回结构

### 6.1. Result\<T\>

| 字段 | 类型   | 说明                     |
| ---- | ------ | ------------------------ |
| code | int    | 状态码: 200-成功 500-异常 |
| msg  | String | 提示信息                 |
| data | T      | 业务数据（泛型）         |

### 6.2. PageResult\<T\>

| 字段    | 类型       | 说明       |
| ------- | ---------- | ---------- |
| total   | long       | 总记录数   |
| pages   | long       | 总页数     |
| current | long       | 当前页码   |
| size    | long       | 每页条数   |
| records | List\<T\>  | 记录列表   |

### 6.3. 错误响应示例

```json
{
    "code": 500,
    "msg": "服务器内部错误",
    "data": null
}
```
