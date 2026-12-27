# 文档索引

| 文档 | 内容 |
| --- | --- |
| [../README.md](../README.md) | 项目介绍、功能清单、架构图、快速启动（英文） |
| [../README.zh-CN.md](../README.zh-CN.md) | 中文说明 |
| [../CONTRIBUTING.md](../CONTRIBUTING.md) | 贡献指南：环境、迁移、测试、多语言 |
| [API.md](API.md) | REST 接口：认证、书籍、订单、支付、售后、物流、实名、举报、隐私、治理后台 |
| [DATABASE.md](DATABASE.md) | 表结构、Flyway 版本、订单/支付/售后状态机、数据保留策略 |
| [INTEGRATION.md](INTEGRATION.md) | 支付/物流/短信/实名/对象存储的适配器与真实渠道替换、回调验签 |
| [TEST-REPORT.md](TEST-REPORT.md) | 自动化测试与端到端冒烟的真实执行记录 |
| [RELEASE-CHECKLIST.md](RELEASE-CHECKLIST.md) | 发布前检查：分支策略、配置安全、迁移、真实渠道接入点、待验证项、demo 账号处理 |

## 当前版本要点

- Spring Boot 3.5 + MyBatis-Plus 3.5 + Flyway（V1–V12）+ MySQL 8
- Vue 3 + Element Plus + vue-i18n（中/英/日/韩/西/法）
- 16 张基础表 + 交易/治理扩展表
- 支付、物流、短信、实名、对象存储均为 Mock 适配器，可离线跑通完整交易闭环；
  production 启动会校验真实渠道参数并 fail-fast

## 截图

截图位于 [screenshots/](screenshots/)，由本地演示数据在 1440×960 视口下生成（Playwright + Chromium），
覆盖中文与英文界面、用户端与管理后台主要页面；端到端流程与测试记录见 [TEST-REPORT.md](TEST-REPORT.md)。
