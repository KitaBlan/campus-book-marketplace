<h3 align="center">📚 CampusBookSwap</h3>
<h3 align="center">校园二手书籍交易交流平台</h3>

<p align="center">
  <img src="https://img.shields.io/badge/JDK-17+-orange.svg" alt="JDK" />
  <img src="https://img.shields.io/badge/Spring%20Boot-3.1.5-brightgreen.svg" alt="Spring Boot" />
  <img src="https://img.shields.io/badge/Vue-3.5-4fc08d.svg" alt="Vue" />
  <img src="https://img.shields.io/badge/MySQL-8.0-blue.svg" alt="MySQL" />
  <img src="https://img.shields.io/badge/License-MIT-yellow.svg" alt="License" />
  <img src="https://img.shields.io/badge/status-stable-success.svg" alt="Status" />
</p>

<p align="center">
  基于 Spring Boot + Vue 3 的全栈校园二手书籍交易交流平台<br>
  毕业设计项目 | 前后端分离 | 含完整需求/设计/论文文档
</p>

---

## ✨ 功能特性

### 👤 用户端
- **注册与登录** — 用户名密码注册 + JWT 无状态认证 + BCrypt 密码加密 + 登录失败速率限制(5次/5分钟)
- **首页浏览** — 轮播公告 + 文字公告滚动条 + 弹窗公告 + 分类标签 + 多条件搜索排序(价格/时间/热度)
- **书籍详情** — 多图切换浏览 + 品相标签 + 卖家信息卡片 + 信用评分 + 历史评价展示
- **发布书籍** — 多图上传(最多9张) + 二级分类级联选择 + 编辑模式(修改后重新审核)
- **购物车** — 批量勾选结算 + 已售出/下架商品不可用视觉标识 + 事务保护下单
- **订单管理** — 完整状态流转(待付款→已付款→已发货→已收货→已完成) + 超时30分钟自动取消 + 买家/卖家双视图
- **收藏功能** — 首页收藏星标实时展示 + 列表管理 + 首次加载自动同步收藏状态
- **信用评价** — 交易后互评(1-5星) + 智能信用分算法(好评率+交易次数+实名加分-低分惩罚)
- **实时聊天** — WebSocket 全局常连 + 消息持久化 + 退出重登历史保留 + 未读计数
- **通知系统** — 下单/付款/发货/收货/审核事件自动推送 + 30秒轮询未读数
- **收货地址** — CRUD + 默认地址管理 + 原子设置(防并发多默认)
- **个人中心** — 资料修改 + 密码修改 + 头像上传 + 信用评分展示

### 🛡️ 管理员端
- **仪表盘** — ECharts 7天订单趋势折线图 + 分类分布饼图 + 6项统计卡片
- **用户管理** — 分页搜索 + 启用/禁用(不可禁用自己)
- **书籍审核** — 通过/驳回(含原因) + 强制删除违规书籍 + 待审/已审双标签
- **订单管理** — 全量订单查看 + 订单号/状态筛选
- **分类管理** — 二级分类树 CRUD + sortOrder 排序
- **公告管理** — 三种类型(轮播banner/文字text/弹窗popup) + 封面图 + 跳转链接 + 发布/草稿切换
- **反馈管理** — 分类查看 + 回复处理
- **审计日志** — 9种操作类型记录 + IP追踪(优先X-Forwarded-For) + 分页筛选

### 🔒 安全特性
- JWT 无状态认证 + tokenVersion 机制(修改密码即时废止旧token) + Spring Security 双层鉴权
- BCrypt 密码哈希(强度因子 12) + 强密码规则(大小写字母+数字)
- 登录失败速率限制(5次/5分钟) + 禁用用户令牌即时失效
- CORS 白名单 + XSS 参数过滤(HtmlUtils.htmlEscape)
- CSP / X-Content-Type-Options / X-Frame-Options 安全响应头
- 文件上传: 扩展名白名单 + Content-Type 校验 + 大小限制 10MB
- 乐观锁(@Version): Book 表 + Order 表(防超卖/防并发冲突)
- 数据脱敏: 手机号 138****1234 / 邮箱 u***r@domain.com
- 管理员自保护: 不可禁自己、不可发布/下单/评价
- 审计日志全记录(含delete_book/delete_review过滤)

---

## 🛠 技术栈

| 层级 | 技术 | 版本 |
|------|------|------|
| **前端框架** | Vue 3 + Composition API | 3.5 |
| **UI 组件库** | Element Plus (按需导入) | 2.14 |
| **状态管理** | Pinia | 2.3 |
| **路由** | Vue Router | 4.6 |
| **HTTP 客户端** | Axios | 1.16 |
| **构建工具** | Vite | 6.4 |
| **后端框架** | Spring Boot | 3.1.5 |
| **安全框架** | Spring Security + JWT | 6.x + jjwt 0.12.3 |
| **ORM** | MyBatis-Plus | 3.5.5 |
| **数据库** | MySQL | 8.0 |
| **实时通信** | Spring WebSocket | — |
| **API 文档** | Knife4j (Swagger) | 4.4.0 |
| **工具库** | Hutool + Lombok | 5.8.25 + 1.18.38 |

---

## 📁 项目结构

```
CampusBookSwap/
├── campus-book-server/                # 后端 Spring Boot 工程 (84个Java文件)
│   ├── src/main/java/com/campusbook/
│   │   ├── config/                    # Security, WebMvc, WebSocket, MyBatisPlus, XssFilter, ...
│   │   ├── controller/                # 13个REST控制器
│   │   ├── service/impl/              # 13个业务实现
│   │   ├── mapper/                    # 11个Mapper接口
│   │   ├── entity/                    # 14个数据库实体
│   │   ├── dto/vo/                    # 请求DTO + 响应VO
│   │   ├── common/                    # 统一响应 + 异常处理
│   │   ├── security/                  # JWT + WebSocket Handler + 安全上下文
│   │   └── task/                      # 定时任务(超时订单取消)
│   ├── src/main/resources/
│   │   ├── application.yml            # 主配置(环境变量覆盖)
│   │   └── mapper/                    # 3个XML映射文件
│   └── pom.xml
│
├── campus-book-client/                # 前端 Vue 3 工程 (47个Vue/JS文件)
│   ├── src/
│   │   ├── api/                       # 13个API请求模块
│   │   ├── components/                # ChatWindow, ChatList, BookCard, ImageUploader
│   │   ├── layouts/                   # MainLayout(毛玻璃导航+页脚)
│   │   ├── router/                    # 路由表+权限守卫
│   │   ├── stores/                    # user + chat 状态管理
│   │   ├── utils/                     # Axios封装 + WebSocket管理器
│   │   ├── assets/styles/             # 设计系统(Indigo-Purple渐变色系)
│   │   └── views/                     # 18个业务页面
│   │       ├── home/                  # 首页(Hero区域+分类胶囊+多条件筛选)
│   │       ├── book/                  # 书籍详情 + 发布编辑
│   │       ├── cart/                  # 购物车(毛玻璃底栏)
│   │       ├── order/                 # 订单列表
│   │       ├── chat/                  # 实时聊天
│   │       ├── user/                  # 登录/注册/个人中心/我的发布/收藏
│   │       └── admin/                 # 仪表盘/用户/审核/订单/分类/公告/日志/反馈
│   ├── index.html                     # ECharts CDN引入
│   └── vite.config.js                 # 代理配置 + 按需导入 + 分包
│
├── sql/
│   └── campus_book.sql                # 完整建库脚本(16张表+默认数据)
│
├── 文档/                              # 项目文档
│   ├── 需求文档.md                     # 软件需求规格说明书
│   ├── 设计书.md                       # 系统设计说明书
│   ├── 项目文档.md                     # 项目完整文档
│   └── 毕业设计论文.md                  # 毕业论文(12000+字)
│
├── 一键启动.bat                        # Windows一键启动脚本
├── 一键停止.bat                        # Windows停止脚本
└── README.md
```

---

## 🚀 快速开始

### 环境要求

| 工具 | 最低版本 | 说明 |
|------|----------|------|
| JDK | 17+ | 后端运行环境 |
| Maven | 3.8+ | 后端构建 |
| Node.js | 18+ | 前端运行环境 |
| MySQL | 8.0+ | 数据库 |

### 1️⃣ 克隆项目

```bash
git clone https://github.com/KitaBlan/Campus-Second-Hand-Book-Trading-and-Exchange-Platform.git
cd CampusBookSwap
```

### 2️⃣ 初始化数据库

```bash
mysql -u root -p < sql/campus_book.sql
```

脚本会创建 `campus_book` 数据库、16张业务表、索引约束、30条默认分类数据和默认管理员账号。

### 3️⃣ 启动后端

```bash
cd campus-book-server
mvn spring-boot:run
```

后端默认监听 `http://localhost:8080`，Knife4j 接口文档：`http://localhost:8080/doc.html`

> 也可通过环境变量覆盖配置（见下方环境变量表）。

### 4️⃣ 启动前端

```bash
cd campus-book-client
npm install
npm run dev
```

前端默认监听 `http://localhost:5173`，已配置代理转发 API 请求到后端。

### 5️⃣ 登录系统

| 用户名 | 密码 | 角色 |
|--------|------|------|
| `admin` | `admin123` | 管理员 |

普通用户请通过注册页面创建。

---

## ⚙️ 环境变量

| 变量 | 默认值 | 说明 |
|------|--------|------|
| `SERVER_PORT` | `8080` | 后端端口 |
| `MYSQL_URL` | `jdbc:mysql://localhost:3306/campus_book?useUnicode=true&characterEncoding=utf-8&serverTimezone=Asia/Shanghai` | 数据库连接 |
| `MYSQL_USERNAME` | `root` | 数据库用户 |
| `MYSQL_PASSWORD` | `123456` | 数据库密码 |
| `JWT_SECRET` | *(内置演示密钥)* | JWT 签名密钥，**生产环境必须修改** |
| `JWT_EXPIRATION` | `86400000` | Token 有效期(毫秒)，默认24h |
| `UPLOAD_PATH` | `uploads` | 图片上传目录 |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173` | 跨域白名单(逗号分隔) |
| `DEFAULT_ADMIN_USERNAME` | `admin` | 默认管理员用户名 |
| `DEFAULT_ADMIN_PASSWORD` | `admin123` | 默认管理员密码 |

示例：

```bash
# 生产部署
export JWT_SECRET="your-production-256-bit-secret"
export CORS_ALLOWED_ORIGINS="https://yourdomain.com"
java -jar campus-book-server-1.0.0.jar
```

---

## 🗄️ 数据库设计

**16 张业务表：**

| 表名 | 说明 | 关键特性 |
|------|------|----------|
| `user` | 用户表 | BCrypt密码、逻辑删除、信用分、token_version |
| `book` | 书籍表 | 乐观锁@Version、逻辑删除、状态机 |
| `book_category` | 分类表 | 二级树结构(parent_id) |
| `book_image` | 图片表 | UUID文件名、排序 |
| `cart` | 购物车 | 唯一约束(user_id, book_id) |
| `order` | 订单表 | 乐观锁@Version、唯一订单号、状态机 |
| `review` | 评价表 | 唯一约束(order_id, reviewer_id) |
| `favorite` | 收藏表 | 唯一约束(user_id, book_id) |
| `message` | 聊天消息表 | 已读标记、联合索引 |
| `announcement` | 公告表 | 三种类型(banner/text/popup) |
| `feedback` | 反馈表 | bug/feature/report 分类 |
| `notification` | 通知表 | 订单/审核/消息事件 |
| `audit_log` | 审计日志 | 管理员操作全记录 |
| `address` | 地址表 | 默认地址管理 |
| `user_device` | 设备表(预留) | 扩展风控 |
| `dispute` | 纠纷表(预留) | 扩展仲裁 |

---

## 📡 API 概览

所有接口遵循 RESTful 规范，统一返回格式：

```json
{"code": 200, "message": "success", "data": {}}
```

| 模块 | 路径前缀 | 鉴权 | 主要功能 |
|------|----------|:----:|----------|
| 用户 | `/api/user` | 部分公开 | 注册、登录、个人中心、密码修改 |
| 书籍 | `/api/book` | 读公开/写认证 | 列表/搜索/详情(公开)、发布/编辑/下架/删除 |
| 分类 | `/api/categories` | 公开 | 分类列表 |
| 公告 | `/api/announcements` | 公开 | 已发布公告 |
| 购物车 | `/api/cart` | 认证 | 加入/移除/查询/清空 |
| 订单 | `/api/order` | 认证 | 创建/批量/列表/详情/状态/取消 |
| 聊天 | `/api/chat` + `/ws/chat` | 认证+JWT握手 | HTTP降级 + WebSocket实时 |
| 评价 | `/api/review` | 读公开/写认证 | 创建/查询 |
| 通知 | `/api/notification` | 认证 | 列表/未读数/已读 |
| 收藏 | `/api/favorite` | 认证 | 收藏/取消/检查/列表 |
| 文件 | `/api/file` | 认证 | 图片上传 |
| 地址 | `/api/address` | 认证 | CRUD + 默认 |
| 反馈 | `/api/feedback` | 认证(POST) | 提交/管理员查看/回复 |
| 管理 | `/api/admin/**` | ADMIN | 用户/审核/订单/分类/公告/统计/日志 |

完整 API 文档见 [项目文档](文档/项目文档.md) 或启动后访问 `http://localhost:8080/doc.html`。

---

## 🖼️ 界面预览

### 用户端

| 首页 | 书籍详情 | 购物车 |
|:---:|:---:|:---:|
| 分类筛选 + 搜索排序 + 轮播公告 | 多图浏览 + 卖家信息 + 评价展示 | 批量勾选 + 不可用标识 |

| 发布书籍 | 订单列表 | 实时聊天 |
|:---:|:---:|:---:|
| 多图上传 + 级联分类 | 状态流转 + 买家/卖家双视图 | WebSocket实时 + 未读计数 |

### 管理端

| 仪表盘 | 书籍审核 | 审计日志 |
|:---:|:---:|:---:|
| ECharts图表 + 统计卡片 | 通过/驳回 + 强制删除 | 操作全记录 + IP追踪 |

---

## 📝 文档索引

| 文档 | 说明 |
|------|------|
| [需求文档](文档/需求文档.md) | GB/T 8567 软件需求规格说明书 |
| [设计书](文档/设计书.md) | 系统设计说明书(架构/数据库/接口/安全) |
| [项目文档](文档/项目文档.md) | 项目完整文档(API参考/路由表/部署/优化记录) |
| [毕业设计论文](文档/毕业设计论文.md) | 毕业论文(12000+字, 18条参考文献) |

---

## 🔧 生产部署

```bash
# 后端打包
cd campus-book-server
mvn clean package -DskipTests
java -jar target/campus-book-server-1.0.0.jar

# 前端构建
cd campus-book-client
npm run build
# 将 dist/ 目录部署到 Nginx，配置反向代理：
#   /api → http://backend:8080
#   /uploads → http://backend:8080
#   /ws → ws://backend:8080
```

Nginx 配置示例：

```nginx
server {
    listen 80;
    server_name your-domain.com;

    root /path/to/dist;
    index index.html;

    location /api/ {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    }

    location /ws/ {
        proxy_pass http://127.0.0.1:8080;
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";
    }

    location /uploads/ {
        proxy_pass http://127.0.0.1:8080;
    }

    location / {
        try_files $uri $uri/ /index.html;
    }
}
```

---

## 🤝 贡献

欢迎提交 Issue 和 Pull Request。

---

## 📄 许可证

本项目采用 [MIT License](LICENSE.txt) 开源。

---

<p align="center">
  <sub>毕业设计项目 | 2026年5月</sub>
</p>
