-- Demo data used only with the `demo` profile (spring.flyway.locations adds db/seed).
-- Idempotent: every statement is INSERT IGNORE, safe to re-run.

-- =====================================================================
-- 校园二手书籍交易交流平台  演示数据（由真实种子脚本生成）
-- 说明：管理员 admin / Admin@123456；学生账号 xiaoming 等 / Student@123
-- 依赖 schema.sql，执行: mysql -uroot -p bookmarket < seed.sql
-- =====================================================================
SET NAMES utf8mb4;

-- 用户（BCrypt strength=12）
INSERT IGNORE INTO `user` (id, username, password, nickname, phone, email, role, credit_score, status, real_name, token_version, created_at) VALUES (1, 'admin', '$2b$12$SD9u3e7mnoLUqC09loG8VeShB.lPJx1h5zrHXDwCl.w3qW3HDJ2Ai', '平台管理员', '13800000001', 'admin@campus.edu.cn', 'ADMIN', 60, 1, '系统管理员', 0, DATE_SUB(NOW(), INTERVAL 54 DAY));
INSERT IGNORE INTO `user` (id, username, password, nickname, phone, email, role, credit_score, status, real_name, token_version, created_at) VALUES (2, 'xiaoming', '$2b$12$YgJ41wWok4vwkYR8RyIexeOeDLoedWRkcQisYJhD7Xr7J37.9p2A6', '小明同学', '13812340001', 'xiaoming@campus.edu.cn', 'USER', 60, 1, '李明', 0, DATE_SUB(NOW(), INTERVAL 48 DAY));
INSERT IGNORE INTO `user` (id, username, password, nickname, phone, email, role, credit_score, status, real_name, token_version, created_at) VALUES (3, 'xiaohong', '$2b$12$ATeOZNg02kYV/TZ1.dM0suJrukhBTApSg1Y/kecc10gEt7acBS6gy', '红红', '13812340002', 'xiaohong@campus.edu.cn', 'USER', 60, 1, '王红', 0, DATE_SUB(NOW(), INTERVAL 42 DAY));
INSERT IGNORE INTO `user` (id, username, password, nickname, phone, email, role, credit_score, status, real_name, token_version, created_at) VALUES (4, 'zhangwei', '$2b$12$3ZuyRx6wR56PCsOlZwKP3en0vQsw1rzVIloy6uePpXkZZvPFS.IrG', '张伟', '13812340003', 'zhangwei@campus.edu.cn', 'USER', 60, 1, '', 0, DATE_SUB(NOW(), INTERVAL 36 DAY));
INSERT IGNORE INTO `user` (id, username, password, nickname, phone, email, role, credit_score, status, real_name, token_version, created_at) VALUES (5, 'liuyang', '$2b$12$l5zDZ7uQNxvAXly1sFvvTuFa/kKV61Q/dvrE2yeMGEvtbMWKyimUm', '刘洋', '13812340004', 'liuyang@campus.edu.cn', 'USER', 60, 1, '', 0, DATE_SUB(NOW(), INTERVAL 30 DAY));
INSERT IGNORE INTO `user` (id, username, password, nickname, phone, email, role, credit_score, status, real_name, token_version, created_at) VALUES (6, 'chenjing', '$2b$12$qYS0qoziJXJNjBvjqzpDXeHor.oizWzd7w4B8adk29OmzH3vqqvgm', '陈静', '13812340005', 'chenjing@campus.edu.cn', 'USER', 60, 1, '陈静', 0, DATE_SUB(NOW(), INTERVAL 24 DAY));
INSERT IGNORE INTO `user` (id, username, password, nickname, phone, email, role, credit_score, status, real_name, token_version, created_at) VALUES (7, 'zhaolei', '$2b$12$GxDzpHnRFviAs5AApJKZ1eRMAIHgzTyHxLDcJeWFfpqxHqYcxB6tq', '赵磊', '13812340006', 'zhaolei@campus.edu.cn', 'USER', 60, 1, '', 0, DATE_SUB(NOW(), INTERVAL 18 DAY));

-- 分类（一级 + 二级）
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (1, '教材教辅', 0, 1, 'Reading', 1);
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (2, '考研考证', 0, 2, 'Medal', 1);
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (3, '课外读物', 0, 3, 'Notebook', 1);
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (4, '工具书', 0, 4, 'Collection', 1);
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (10, '公共基础课', 1, 1, '', 1);
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (11, '计算机类', 1, 2, '', 1);
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (12, '电子信息类', 1, 3, '', 1);
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (13, '经济管理类', 1, 4, '', 1);
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (14, '外语类', 1, 5, '', 1);
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (15, '机械工程类', 1, 6, '', 1);
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (16, '艺术设计类', 1, 7, '', 1);
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (20, '考研资料', 2, 1, '', 1);
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (21, '英语四六级', 2, 2, '', 1);
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (22, '计算机等级', 2, 3, '', 1);
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (23, '职业资格', 2, 4, '', 1);
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (30, '文学小说', 3, 1, '', 1);
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (31, '历史人文', 3, 2, '', 1);
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (32, '科普读物', 3, 3, '', 1);
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (40, '字典词典', 4, 1, '', 1);
INSERT IGNORE INTO book_category (id, name, parent_id, sort, icon, status) VALUES (41, '专业手册', 4, 2, '', 1);

-- 书籍
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (1, '高等数学（第八版）上册', '同济大学数学系', '9787040589818', '高等教育出版社', '全校公共课', '高等数学', 59.8, 18.0, 4, 10, '课本仅使用一学期，封面有轻微使用痕迹，内页干净无笔记，可正常上课使用。', '/uploads/covers/b01_1.png', 2, 'sold', NULL, 270, 0, DATE_SUB(NOW(), INTERVAL 6 DAY), DATE_SUB(NOW(), INTERVAL 6 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (2, '线性代数（第七版）', '同济大学数学系', '9787040592931', '高等教育出版社', '全校公共课', '线性代数', 38.0, 12.0, 5, 10, '正版教材，无缺页无涂写，重点章节有少量铅笔标记，可擦除。', '/uploads/covers/b02_1.png', 3, 'approved', NULL, 64, 0, DATE_SUB(NOW(), INTERVAL 16 DAY), DATE_SUB(NOW(), INTERVAL 16 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (3, '概率论与数理统计（第五版）', '盛骤 等', '9787040512038', '高等教育出版社', '全校公共课', '概率论与数理统计', 42.5, 15.0, 4, 10, '考研复习用书，做过部分习题，答案页完整，适合下一届同学继续使用。', '/uploads/covers/b03_1.png', 4, 'approved', NULL, 128, 0, DATE_SUB(NOW(), INTERVAL 15 DAY), DATE_SUB(NOW(), INTERVAL 15 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (4, '大学物理（上）', '马文蔚', '9787040535940', '高等教育出版社', '全校公共课', '大学物理', 52.0, 16.0, 3, 10, '社团换届清理出来的旧书，保存良好，书角略有磨损，不影响阅读。', '/uploads/covers/b04_1.png', 5, 'approved', NULL, 284, 0, DATE_SUB(NOW(), INTERVAL 17 DAY), DATE_SUB(NOW(), INTERVAL 17 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (5, '思想道德与法治（2023年版）', '本书编写组', '9787040599022', '高等教育出版社', '全校公共课', '思想道德与法治', 26.0, 8.0, 4, 10, '课程结束闲置，几乎全新，买来只翻过几次，支持校内当面交易。', '/uploads/covers/b05_1.png', 6, 'approved', NULL, 95, 0, DATE_SUB(NOW(), INTERVAL 20 DAY), DATE_SUB(NOW(), INTERVAL 20 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (6, 'Java核心技术 卷I（第12版）', '凯·S.霍斯特曼', '9787111688869', '机械工业出版社', '计算机应用技术', 'Java程序设计', 149.0, 55.0, 4, 11, '课本仅使用一学期，封面有轻微使用痕迹，内页干净无笔记，可正常上课使用。', '/uploads/covers/b06_1.png', 7, 'sold', NULL, 214, 0, DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (7, 'Spring Boot实战', '克雷格·沃斯', '9787115433144', '人民邮电出版社', '计算机应用技术', 'Java Web开发', 89.0, 30.0, 4, 11, '正版教材，无缺页无涂写，重点章节有少量铅笔标记，可擦除。', '/uploads/covers/b07_1.png', 2, 'approved', NULL, 357, 0, DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (8, 'Vue.js设计与实现', '霍春阳', '9787115583864', '人民邮电出版社', '计算机应用技术', '前端框架技术', 119.0, 45.0, 5, 11, '考研复习用书，做过部分习题，答案页完整，适合下一届同学继续使用。', '/uploads/covers/b08_1.png', 3, 'approved', NULL, 192, 0, DATE_SUB(NOW(), INTERVAL 26 DAY), DATE_SUB(NOW(), INTERVAL 26 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (9, 'MySQL数据库应用技术', '王珊', '9787040595758', '高等教育出版社', '计算机应用技术', '数据库原理', 45.0, 15.0, 4, 11, '社团换届清理出来的旧书，保存良好，书角略有磨损，不影响阅读。', '/uploads/covers/b09_1.png', 4, 'approved', NULL, 328, 0, DATE_SUB(NOW(), INTERVAL 24 DAY), DATE_SUB(NOW(), INTERVAL 24 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (10, '数据结构（C语言版）', '严蔚敏', '9787302147510', '清华大学出版社', '计算机应用技术', '数据结构', 39.0, 12.0, 3, 11, '课程结束闲置，几乎全新，买来只翻过几次，支持校内当面交易。', '/uploads/covers/b10_1.png', 5, 'approved', NULL, 101, 0, DATE_SUB(NOW(), INTERVAL 21 DAY), DATE_SUB(NOW(), INTERVAL 21 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (11, '算法导论（第三版）', 'Thomas H. Cormen', '9787111407010', '机械工业出版社', '计算机应用技术', '算法分析', 128.0, 48.0, 4, 11, '课本仅使用一学期，封面有轻微使用痕迹，内页干净无笔记，可正常上课使用。', '/uploads/covers/b11_1.png', 6, 'approved', NULL, 263, 0, DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_SUB(NOW(), INTERVAL 7 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (12, '计算机网络（第8版）', '谢希仁', '9787121411748', '电子工业出版社', '计算机应用技术', '计算机网络', 49.0, 18.0, 4, 11, '正版教材，无缺页无涂写，重点章节有少量铅笔标记，可擦除。', '/uploads/covers/b12_1.png', 7, 'sold', NULL, 375, 0, DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (13, '操作系统概念（第九版）', 'Abraham Silberschatz', '9787111599566', '机械工业出版社', '计算机应用技术', '操作系统', 99.0, 35.0, 3, 11, '考研复习用书，做过部分习题，答案页完整，适合下一届同学继续使用。', '/uploads/covers/b13_1.png', 2, 'approved', NULL, 41, 0, DATE_SUB(NOW(), INTERVAL 13 DAY), DATE_SUB(NOW(), INTERVAL 13 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (14, '软件工程导论（第6版）', '张海藩', '9787302297741', '清华大学出版社', '计算机应用技术', '软件工程', 35.0, 10.0, 4, 11, '社团换届清理出来的旧书，保存良好，书角略有磨损，不影响阅读。', '/uploads/covers/b14_1.png', 3, 'approved', NULL, 68, 0, DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_SUB(NOW(), INTERVAL 7 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (15, 'Python编程从入门到实践（第3版）', '埃里克·马瑟斯', '9787115601826', '人民邮电出版社', '计算机应用技术', 'Python程序设计', 89.8, 32.0, 5, 11, '课程结束闲置，几乎全新，买来只翻过几次，支持校内当面交易。', '/uploads/covers/b15_1.png', 4, 'approved', NULL, 332, 0, DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (16, '数字电子技术基础（第六版）', '阎石', '9787040444933', '高等教育出版社', '电子信息工程技术', '数字电子技术', 45.0, 14.0, 3, 12, '课本仅使用一学期，封面有轻微使用痕迹，内页干净无笔记，可正常上课使用。', '/uploads/covers/b16_1.png', 5, 'approved', NULL, 78, 0, DATE_SUB(NOW(), INTERVAL 23 DAY), DATE_SUB(NOW(), INTERVAL 23 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (17, '模拟电子技术基础（第五版）', '童诗白', '9787040444940', '高等教育出版社', '电子信息工程技术', '模拟电子技术', 48.0, 15.0, 4, 12, '正版教材，无缺页无涂写，重点章节有少量铅笔标记，可擦除。', '/uploads/covers/b17_1.png', 6, 'approved', NULL, 98, 0, DATE_SUB(NOW(), INTERVAL 20 DAY), DATE_SUB(NOW(), INTERVAL 20 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (18, '电路分析基础（第五版）', '李瀚荪', '9787040495774', '高等教育出版社', '电子信息工程技术', '电路分析', 42.0, 13.0, 4, 12, '考研复习用书，做过部分习题，答案页完整，适合下一届同学继续使用。', '/uploads/covers/b18_1.png', 7, 'sold', NULL, 404, 0, DATE_SUB(NOW(), INTERVAL 20 DAY), DATE_SUB(NOW(), INTERVAL 20 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (19, '单片机原理及应用（第4版）', '张毅刚', '9787040524320', '高等教育出版社', '电子信息工程技术', '单片机技术', 46.0, 16.0, 3, 12, '社团换届清理出来的旧书，保存良好，书角略有磨损，不影响阅读。', '/uploads/covers/b19_1.png', 2, 'approved', NULL, 261, 0, DATE_SUB(NOW(), INTERVAL 26 DAY), DATE_SUB(NOW(), INTERVAL 26 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (20, '通信原理（第7版）', '樊昌信', '9787118082889', '国防工业出版社', '电子信息工程技术', '通信原理', 58.0, 20.0, 4, 12, '课程结束闲置，几乎全新，买来只翻过几次，支持校内当面交易。', '/uploads/covers/b20_1.png', 3, 'approved', NULL, 400, 0, DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (21, '信号与系统（第三版）', '郑君里', '9787040315164', '高等教育出版社', '电子信息工程技术', '信号与系统', 55.0, 18.0, 4, 12, '课本仅使用一学期，封面有轻微使用痕迹，内页干净无笔记，可正常上课使用。', '/uploads/covers/b21_1.png', 4, 'approved', NULL, 155, 0, DATE_SUB(NOW(), INTERVAL 23 DAY), DATE_SUB(NOW(), INTERVAL 23 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (22, '管理学原理（第13版）', '斯蒂芬·罗宾斯', '9787300273273', '中国人民大学出版社', '经济管理', '管理学原理', 78.0, 26.0, 4, 13, '正版教材，无缺页无涂写，重点章节有少量铅笔标记，可擦除。', '/uploads/covers/b22_1.png', 5, 'sold', NULL, 71, 0, DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (23, '西方经济学（第八版）', '高鸿业', '9787300309736', '中国人民大学出版社', '经济管理', '西方经济学', 68.0, 22.0, 3, 13, '考研复习用书，做过部分习题，答案页完整，适合下一届同学继续使用。', '/uploads/covers/b23_1.png', 6, 'approved', NULL, 340, 0, DATE_SUB(NOW(), INTERVAL 0 DAY), DATE_SUB(NOW(), INTERVAL 0 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (24, '会计学原理（第22版）', '李海波', '9787542967251', '立信会计出版社', '经济管理', '基础会计', 45.0, 12.0, 4, 13, '社团换届清理出来的旧书，保存良好，书角略有磨损，不影响阅读。', '/uploads/covers/b24_1.png', 7, 'approved', NULL, 307, 0, DATE_SUB(NOW(), INTERVAL 24 DAY), DATE_SUB(NOW(), INTERVAL 24 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (25, '市场营销学（第7版）', '吴健安', '9787040519891', '高等教育出版社', '经济管理', '市场营销', 49.0, 15.0, 5, 13, '课程结束闲置，几乎全新，买来只翻过几次，支持校内当面交易。', '/uploads/covers/b25_1.png', 2, 'approved', NULL, 20, 0, DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (26, '新概念英语2（新版）', 'L.G.亚历山大', '9787560026354', '外语教学与研究出版社', '全校公共课', '大学英语', 38.9, 12.0, 4, 14, '课本仅使用一学期，封面有轻微使用痕迹，内页干净无笔记，可正常上课使用。', '/uploads/covers/b26_1.png', 3, 'sold', NULL, 23, 0, DATE_SUB(NOW(), INTERVAL 16 DAY), DATE_SUB(NOW(), INTERVAL 16 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (27, '新视野大学英语视听说教程2', '郑树棠', '9787521318469', '外语教学与研究出版社', '全校公共课', '大学英语视听说', 45.9, 14.0, 4, 14, '正版教材，无缺页无涂写，重点章节有少量铅笔标记，可擦除。', '/uploads/covers/b27_1.png', 4, 'approved', NULL, 74, 0, DATE_SUB(NOW(), INTERVAL 18 DAY), DATE_SUB(NOW(), INTERVAL 18 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (28, '大学英语四级真题超详解', '星火英语', '9787313261717', '上海交通大学出版社', '全校公共课', '大学英语四级', 49.8, 16.0, 3, 21, '考研复习用书，做过部分习题，答案页完整，适合下一届同学继续使用。', '/uploads/covers/b28_1.png', 5, 'approved', NULL, 79, 0, DATE_SUB(NOW(), INTERVAL 23 DAY), DATE_SUB(NOW(), INTERVAL 23 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (29, '考研英语词汇红宝书', '考研英语命题研究组', '9787560569315', '西安交通大学出版社', '考研', '考研英语', 59.8, 20.0, 4, 20, '社团换届清理出来的旧书，保存良好，书角略有磨损，不影响阅读。', '/uploads/covers/b29_1.png', 6, 'sold', NULL, 59, 0, DATE_SUB(NOW(), INTERVAL 17 DAY), DATE_SUB(NOW(), INTERVAL 17 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (30, '考研数学复习全书（数二）', '李永乐', '9787560594737', '西安交通大学出版社', '考研', '考研数学', 79.0, 26.0, 4, 20, '课程结束闲置，几乎全新，买来只翻过几次，支持校内当面交易。', '/uploads/covers/b30_1.png', 7, 'approved', NULL, 279, 0, DATE_SUB(NOW(), INTERVAL 15 DAY), DATE_SUB(NOW(), INTERVAL 15 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (31, '全国计算机等级考试二级MS Office', '未来教育', '9787115535727', '人民邮电出版社', '计算机应用技术', '计算机二级', 42.0, 12.0, 5, 22, '课本仅使用一学期，封面有轻微使用痕迹，内页干净无笔记，可正常上课使用。', '/uploads/covers/b31_1.png', 2, 'approved', NULL, 235, 0, DATE_SUB(NOW(), INTERVAL 22 DAY), DATE_SUB(NOW(), INTERVAL 22 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (32, '计算机二级Python通关题库', '未来教育', '9787115570488', '人民邮电出版社', '计算机应用技术', '计算机二级', 39.0, 11.0, 4, 22, '正版教材，无缺页无涂写，重点章节有少量铅笔标记，可擦除。', '/uploads/covers/b32_1.png', 3, 'sold', NULL, 134, 0, DATE_SUB(NOW(), INTERVAL 12 DAY), DATE_SUB(NOW(), INTERVAL 12 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (33, '活着', '余华', '9787530221532', '北京十月文艺出版社', '课外阅读', '现当代文学', 45.0, 15.0, 5, 30, '考研复习用书，做过部分习题，答案页完整，适合下一届同学继续使用。', '/uploads/covers/b33_1.png', 4, 'pending', NULL, 120, 0, DATE_SUB(NOW(), INTERVAL 21 DAY), DATE_SUB(NOW(), INTERVAL 21 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (34, '平凡的世界（全三册）', '路遥', '9787530216781', '北京十月文艺出版社', '课外阅读', '现当代文学', 108.0, 38.0, 4, 30, '社团换届清理出来的旧书，保存良好，书角略有磨损，不影响阅读。', '/uploads/covers/b34_1.png', 5, 'pending', NULL, 233, 0, DATE_SUB(NOW(), INTERVAL 18 DAY), DATE_SUB(NOW(), INTERVAL 18 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (35, '三体（全集）', '刘慈欣', '9787536692930', '重庆出版社', '课外阅读', '科幻文学', 93.0, 32.0, 4, 30, '课程结束闲置，几乎全新，买来只翻过几次，支持校内当面交易。', '/uploads/covers/b35_1.png', 6, 'pending', NULL, 300, 0, DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (36, '人类简史：从动物到上帝', '尤瓦尔·赫拉利', '9787508647357', '中信出版社', '课外阅读', '历史人文', 68.0, 22.0, 4, 31, '课本仅使用一学期，封面有轻微使用痕迹，内页干净无笔记，可正常上课使用。', '/uploads/covers/b36_1.png', 7, 'rejected', '首次上传图片不够清晰，请补充内页实拍后再提交', 53, 0, DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (37, '时间简史（插图版）', '史蒂芬·霍金', '9787535732309', '湖南科学技术出版社', '课外阅读', '科普读物', 45.0, 14.0, 3, 32, '正版教材，无缺页无涂写，重点章节有少量铅笔标记，可擦除。', '/uploads/covers/b37_1.png', 2, 'off_shelf', NULL, 102, 0, DATE_SUB(NOW(), INTERVAL 0 DAY), DATE_SUB(NOW(), INTERVAL 0 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (38, '现代汉语词典（第7版）', '中国社会科学院语言研究所', '9787100124508', '商务印书馆', '工具书', '现代汉语', 109.0, 40.0, 4, 40, '考研复习用书，做过部分习题，答案页完整，适合下一届同学继续使用。', '/uploads/covers/b38_1.png', 3, 'approved', NULL, 42, 0, DATE_SUB(NOW(), INTERVAL 22 DAY), DATE_SUB(NOW(), INTERVAL 22 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (39, '牛津高阶英汉双解词典（第10版）', 'A.S.霍恩比', '9787100173179', '商务印书馆', '工具书', '英语工具书', 169.0, 60.0, 4, 40, '社团换届清理出来的旧书，保存良好，书角略有磨损，不影响阅读。', '/uploads/covers/b39_1.png', 4, 'approved', NULL, 280, 0, DATE_SUB(NOW(), INTERVAL 16 DAY), DATE_SUB(NOW(), INTERVAL 16 DAY), 0);
INSERT IGNORE INTO book (id, title, author, isbn, publisher, major, course, original_price, price, condition_level, category_id, description, cover_image, seller_id, status, reject_reason, view_count, version, created_at, updated_at, deleted) VALUES (40, '电工电子技术手册', '本书编委会', '9787111450870', '机械工业出版社', '工具书', '电工技术', 88.0, 28.0, 3, 41, '课程结束闲置，几乎全新，买来只翻过几次，支持校内当面交易。', '/uploads/covers/b40_1.png', 5, 'approved', NULL, 171, 0, DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY), 0);

-- 书籍图片（每本 3 张：封面 / 内页实拍 / 书脊细节）
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (1, '/uploads/covers/b01_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (1, '/uploads/covers/b01_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (1, '/uploads/covers/b01_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (2, '/uploads/covers/b02_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (2, '/uploads/covers/b02_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (2, '/uploads/covers/b02_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (3, '/uploads/covers/b03_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (3, '/uploads/covers/b03_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (3, '/uploads/covers/b03_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (4, '/uploads/covers/b04_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (4, '/uploads/covers/b04_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (4, '/uploads/covers/b04_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (5, '/uploads/covers/b05_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (5, '/uploads/covers/b05_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (5, '/uploads/covers/b05_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (6, '/uploads/covers/b06_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (6, '/uploads/covers/b06_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (6, '/uploads/covers/b06_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (7, '/uploads/covers/b07_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (7, '/uploads/covers/b07_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (7, '/uploads/covers/b07_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (8, '/uploads/covers/b08_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (8, '/uploads/covers/b08_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (8, '/uploads/covers/b08_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (9, '/uploads/covers/b09_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (9, '/uploads/covers/b09_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (9, '/uploads/covers/b09_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (10, '/uploads/covers/b10_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (10, '/uploads/covers/b10_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (10, '/uploads/covers/b10_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (11, '/uploads/covers/b11_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (11, '/uploads/covers/b11_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (11, '/uploads/covers/b11_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (12, '/uploads/covers/b12_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (12, '/uploads/covers/b12_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (12, '/uploads/covers/b12_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (13, '/uploads/covers/b13_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (13, '/uploads/covers/b13_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (13, '/uploads/covers/b13_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (14, '/uploads/covers/b14_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (14, '/uploads/covers/b14_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (14, '/uploads/covers/b14_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (15, '/uploads/covers/b15_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (15, '/uploads/covers/b15_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (15, '/uploads/covers/b15_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (16, '/uploads/covers/b16_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (16, '/uploads/covers/b16_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (16, '/uploads/covers/b16_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (17, '/uploads/covers/b17_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (17, '/uploads/covers/b17_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (17, '/uploads/covers/b17_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (18, '/uploads/covers/b18_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (18, '/uploads/covers/b18_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (18, '/uploads/covers/b18_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (19, '/uploads/covers/b19_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (19, '/uploads/covers/b19_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (19, '/uploads/covers/b19_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (20, '/uploads/covers/b20_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (20, '/uploads/covers/b20_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (20, '/uploads/covers/b20_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (21, '/uploads/covers/b21_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (21, '/uploads/covers/b21_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (21, '/uploads/covers/b21_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (22, '/uploads/covers/b22_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (22, '/uploads/covers/b22_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (22, '/uploads/covers/b22_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (23, '/uploads/covers/b23_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (23, '/uploads/covers/b23_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (23, '/uploads/covers/b23_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (24, '/uploads/covers/b24_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (24, '/uploads/covers/b24_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (24, '/uploads/covers/b24_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (25, '/uploads/covers/b25_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (25, '/uploads/covers/b25_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (25, '/uploads/covers/b25_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (26, '/uploads/covers/b26_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (26, '/uploads/covers/b26_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (26, '/uploads/covers/b26_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (27, '/uploads/covers/b27_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (27, '/uploads/covers/b27_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (27, '/uploads/covers/b27_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (28, '/uploads/covers/b28_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (28, '/uploads/covers/b28_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (28, '/uploads/covers/b28_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (29, '/uploads/covers/b29_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (29, '/uploads/covers/b29_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (29, '/uploads/covers/b29_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (30, '/uploads/covers/b30_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (30, '/uploads/covers/b30_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (30, '/uploads/covers/b30_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (31, '/uploads/covers/b31_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (31, '/uploads/covers/b31_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (31, '/uploads/covers/b31_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (32, '/uploads/covers/b32_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (32, '/uploads/covers/b32_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (32, '/uploads/covers/b32_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (33, '/uploads/covers/b33_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (33, '/uploads/covers/b33_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (33, '/uploads/covers/b33_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (34, '/uploads/covers/b34_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (34, '/uploads/covers/b34_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (34, '/uploads/covers/b34_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (35, '/uploads/covers/b35_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (35, '/uploads/covers/b35_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (35, '/uploads/covers/b35_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (36, '/uploads/covers/b36_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (36, '/uploads/covers/b36_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (36, '/uploads/covers/b36_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (37, '/uploads/covers/b37_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (37, '/uploads/covers/b37_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (37, '/uploads/covers/b37_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (38, '/uploads/covers/b38_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (38, '/uploads/covers/b38_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (38, '/uploads/covers/b38_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (39, '/uploads/covers/b39_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (39, '/uploads/covers/b39_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (39, '/uploads/covers/b39_3.png', 3);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (40, '/uploads/covers/b40_1.png', 1);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (40, '/uploads/covers/b40_2.png', 2);
INSERT IGNORE INTO book_image (book_id, url, sort) VALUES (40, '/uploads/covers/b40_3.png', 3);

-- 订单（覆盖 pending/paid/shipped/completed 状态，用于订单状态机演示）
INSERT IGNORE INTO orders (id, order_no, buyer_id, seller_id, book_id, book_title, cover_image, amount, status, remark, pay_time, ship_time, receive_time, complete_time, version, created_at, updated_at) VALUES (1, 'BM2026120800000001', 2, 3, 1, '高等数学（第八版）上册', '/uploads/covers/b01_1.png', 18.0, 'completed', '校内当面交易', DATE_SUB(NOW(), INTERVAL 12 DAY), DATE_SUB(NOW(), INTERVAL 11 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY), 0, DATE_SUB(NOW(), INTERVAL 12 DAY), DATE_SUB(NOW(), INTERVAL 12 DAY));
INSERT IGNORE INTO orders (id, order_no, buyer_id, seller_id, book_id, book_title, cover_image, amount, status, remark, pay_time, ship_time, receive_time, complete_time, version, created_at, updated_at) VALUES (2, 'BM2026121100000002', 4, 2, 6, 'Java核心技术 卷I（第12版）', '/uploads/covers/b06_1.png', 55.0, 'completed', '校内当面交易', DATE_SUB(NOW(), INTERVAL 9 DAY), DATE_SUB(NOW(), INTERVAL 8 DAY), DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_SUB(NOW(), INTERVAL 7 DAY), 0, DATE_SUB(NOW(), INTERVAL 9 DAY), DATE_SUB(NOW(), INTERVAL 9 DAY));
INSERT IGNORE INTO orders (id, order_no, buyer_id, seller_id, book_id, book_title, cover_image, amount, status, remark, pay_time, ship_time, receive_time, complete_time, version, created_at, updated_at) VALUES (3, 'BM2026121300000003', 5, 3, 12, '计算机网络（第8版）', '/uploads/covers/b12_1.png', 18.0, 'completed', '校内当面交易', DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_SUB(NOW(), INTERVAL 6 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY), 0, DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_SUB(NOW(), INTERVAL 7 DAY));
INSERT IGNORE INTO orders (id, order_no, buyer_id, seller_id, book_id, book_title, cover_image, amount, status, remark, pay_time, ship_time, receive_time, complete_time, version, created_at, updated_at) VALUES (4, 'BM2026121500000004', 2, 5, 18, '电路分析基础（第五版）', '/uploads/covers/b18_1.png', 13.0, 'completed', '校内当面交易', DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY), 0, DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY));
INSERT IGNORE INTO orders (id, order_no, buyer_id, seller_id, book_id, book_title, cover_image, amount, status, remark, pay_time, ship_time, receive_time, complete_time, version, created_at, updated_at) VALUES (5, 'BM2026121700000005', 6, 2, 22, '管理学原理（第13版）', '/uploads/covers/b22_1.png', 26.0, 'completed', '校内当面交易', DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY), 0, DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY));
INSERT IGNORE INTO orders (id, order_no, buyer_id, seller_id, book_id, book_title, cover_image, amount, status, remark, pay_time, ship_time, receive_time, complete_time, version, created_at, updated_at) VALUES (6, 'BM2026121800000006', 7, 4, 26, '新概念英语2（新版）', '/uploads/covers/b26_1.png', 12.0, 'shipped', '校内当面交易', DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY), NULL, NULL, 0, DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY));
INSERT IGNORE INTO orders (id, order_no, buyer_id, seller_id, book_id, book_title, cover_image, amount, status, remark, pay_time, ship_time, receive_time, complete_time, version, created_at, updated_at) VALUES (7, 'BM2026121900000007', 3, 6, 29, '考研英语词汇红宝书', '/uploads/covers/b29_1.png', 20.0, 'paid', '校内当面交易', DATE_SUB(NOW(), INTERVAL 1 DAY), NULL, NULL, NULL, 0, DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY));
INSERT IGNORE INTO orders (id, order_no, buyer_id, seller_id, book_id, book_title, cover_image, amount, status, remark, pay_time, ship_time, receive_time, complete_time, version, created_at, updated_at) VALUES (8, 'BM2026122000000008', 4, 7, 32, '计算机二级Python通关题库', '/uploads/covers/b32_1.png', 11.0, 'pending', '校内当面交易', NULL, NULL, NULL, NULL, 0, DATE_SUB(NOW(), INTERVAL 0 DAY), DATE_SUB(NOW(), INTERVAL 0 DAY));

-- 评价（已完成订单的双向评价）
INSERT IGNORE INTO review (order_id, from_user_id, to_user_id, rating, content, created_at) VALUES (1, 2, 3, 5, '书很新，卖家很爽快，约在图书馆门口交易，非常顺利。', DATE_SUB(NOW(), INTERVAL 9 DAY));
INSERT IGNORE INTO review (order_id, from_user_id, to_user_id, rating, content, created_at) VALUES (1, 3, 2, 4, '买家准时到场，付款及时，推荐交易。', DATE_SUB(NOW(), INTERVAL 8 DAY));
INSERT IGNORE INTO review (order_id, from_user_id, to_user_id, rating, content, created_at) VALUES (2, 4, 2, 4, '内页有一点笔记，但整体不错，价格实惠。', DATE_SUB(NOW(), INTERVAL 7 DAY));
INSERT IGNORE INTO review (order_id, from_user_id, to_user_id, rating, content, created_at) VALUES (2, 2, 4, 5, '沟通顺畅，交易愉快，希望以后还有合作。', DATE_SUB(NOW(), INTERVAL 6 DAY));
INSERT IGNORE INTO review (order_id, from_user_id, to_user_id, rating, content, created_at) VALUES (3, 5, 3, 2, '书角和描述略有出入，包装一般，希望下次注意。', DATE_SUB(NOW(), INTERVAL 5 DAY));
INSERT IGNORE INTO review (order_id, from_user_id, to_user_id, rating, content, created_at) VALUES (3, 3, 5, 3, '买家确认较慢，其他都正常。', DATE_SUB(NOW(), INTERVAL 4 DAY));
INSERT IGNORE INTO review (order_id, from_user_id, to_user_id, rating, content, created_at) VALUES (4, 2, 5, 5, '很满意，书几乎全新，卖家还送了笔记。', DATE_SUB(NOW(), INTERVAL 3 DAY));
INSERT IGNORE INTO review (order_id, from_user_id, to_user_id, rating, content, created_at) VALUES (4, 5, 2, 5, '买家很好沟通，交易过程愉快。', DATE_SUB(NOW(), INTERVAL 2 DAY));
INSERT IGNORE INTO review (order_id, from_user_id, to_user_id, rating, content, created_at) VALUES (5, 6, 2, 3, '发货稍慢，书本身没问题。', DATE_SUB(NOW(), INTERVAL 1 DAY));
INSERT IGNORE INTO review (order_id, from_user_id, to_user_id, rating, content, created_at) VALUES (5, 2, 6, 4, '买家很礼貌，交易顺利。', DATE_SUB(NOW(), INTERVAL 1 DAY));
-- 命中敏感词、进入人工审核队列的评价（演示内容审核后台）
INSERT IGNORE INTO review (order_id, from_user_id, to_user_id, rating, content, status, created_at) VALUES (6, 4, 7, 5, '书写得不错，价格也合适，可以加微信私下转账再便宜一点吗？', 'pending', DATE_SUB(NOW(), INTERVAL 3 HOUR));
INSERT IGNORE INTO review (order_id, from_user_id, to_user_id, rating, content, status, created_at) VALUES (7, 6, 3, 3, '包装有一点压痕，其他都好，能不能私下转账退我几块钱？', 'pending', DATE_SUB(NOW(), INTERVAL 2 HOUR));

-- 按信用分算法回填用户信用分
UPDATE `user` SET credit_score=100 WHERE id=2;
UPDATE `user` SET credit_score=84 WHERE id=3;
UPDATE `user` SET credit_score=92 WHERE id=4;
UPDATE `user` SET credit_score=79 WHERE id=5;
UPDATE `user` SET credit_score=100 WHERE id=6;
UPDATE `user` SET credit_score=60 WHERE id=7;

-- 购物车 / 收藏
INSERT IGNORE INTO cart (user_id, book_id, selected) VALUES (2, 3, 1);
INSERT IGNORE INTO cart (user_id, book_id, selected) VALUES (2, 8, 1);
INSERT IGNORE INTO cart (user_id, book_id, selected) VALUES (2, 15, 1);
INSERT IGNORE INTO favorite (user_id, book_id) VALUES (2, 7);
INSERT IGNORE INTO favorite (user_id, book_id) VALUES (2, 9);
INSERT IGNORE INTO favorite (user_id, book_id) VALUES (2, 11);
INSERT IGNORE INTO favorite (user_id, book_id) VALUES (2, 35);

-- 聊天消息（含离线未读）
INSERT IGNORE INTO message (from_id, to_id, content, is_read, created_at) VALUES (2, 3, '同学你好，《高等数学》还在吗？可以校内当面交易吗？', 1, DATE_SUB(NOW(), INTERVAL 3 DAY));
INSERT IGNORE INTO message (from_id, to_id, content, is_read, created_at) VALUES (3, 2, '在的，书很新，图书馆门口就可以。', 1, DATE_SUB(NOW(), INTERVAL 3 DAY));
INSERT IGNORE INTO message (from_id, to_id, content, is_read, created_at) VALUES (2, 3, '好的，那我明天下午三点过去，可以吗？', 1, DATE_SUB(NOW(), INTERVAL 2 DAY));
INSERT IGNORE INTO message (from_id, to_id, content, is_read, created_at) VALUES (3, 2, '可以，到了给我发消息。', 0, DATE_SUB(NOW(), INTERVAL 2 DAY));
INSERT IGNORE INTO message (from_id, to_id, content, is_read, created_at) VALUES (4, 2, '《Java核心技术》还有吗？价格能再商量一下吗？', 1, DATE_SUB(NOW(), INTERVAL 1 DAY));
INSERT IGNORE INTO message (from_id, to_id, content, is_read, created_at) VALUES (2, 4, '还有的，55 元已经很实惠了，可以送你一本实验指导。', 0, DATE_SUB(NOW(), INTERVAL 1 DAY));

-- 公告（三种类型）
INSERT IGNORE INTO announcement (title, content, type, status, publish_time, created_at) VALUES ('平台交易规则（必读）', '1. 请勿发布盗版、复印教材；2. 建议在校内公共场所当面交易；3. 交易完成后请及时确认收货并评价，共同维护信用体系。', 'normal', 1, DATE_SUB(NOW(), INTERVAL 8 DAY), DATE_SUB(NOW(), INTERVAL 8 DAY));
INSERT IGNORE INTO announcement (title, content, type, status, publish_time, created_at) VALUES ('双十二校园换书节开始啦', '12 月 12 日至 12 月 20 日，发布并成功交易一本书，可获得平台信用加分与精美书签一份。快来清理书架，让旧书遇见新主人！', 'popup', 1, DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY));
INSERT IGNORE INTO announcement (title, content, type, status, publish_time, created_at) VALUES ('系统维护通知：本周六 23:00-24:00 暂停服务', '为提升系统稳定性，平台将于本周六晚进行例行维护，期间无法下单与聊天，请提前安排交易。', 'scroll', 1, DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY));

-- 通知
INSERT IGNORE INTO notification (user_id, title, content, type, biz_id, is_read, created_at) VALUES (2, '订单已完成', '你购买的《高等数学（第八版）上册》已确认收货，快去评价卖家吧。', 'order', 1, 1, DATE_SUB(NOW(), INTERVAL 10 DAY));
INSERT IGNORE INTO notification (user_id, title, content, type, biz_id, is_read, created_at) VALUES (2, '新消息提醒', '红红 给你发来一条新消息。', 'chat', NULL, 0, DATE_SUB(NOW(), INTERVAL 2 DAY));
INSERT IGNORE INTO notification (user_id, title, content, type, biz_id, is_read, created_at) VALUES (3, '书籍审核通过', '你发布的《高等数学（第八版）上册》已通过审核，正在展示中。', 'audit', 2, 1, DATE_SUB(NOW(), INTERVAL 11 DAY));
INSERT IGNORE INTO notification (user_id, title, content, type, biz_id, is_read, created_at) VALUES (3, '订单待发货', '买家已付款，请尽快发货或约定当面交易。', 'order', 7, 0, DATE_SUB(NOW(), INTERVAL 1 DAY));
INSERT IGNORE INTO notification (user_id, title, content, type, biz_id, is_read, created_at) VALUES (2, '书籍待审核', '你发布的《算法导论（第三版）》已提交，管理员将在 24 小时内完成审核。', 'audit', 11, 0, DATE_SUB(NOW(), INTERVAL 0 DAY));

-- 反馈
INSERT IGNORE INTO feedback (user_id, type, content, contact, status, reply, created_at) VALUES (2, '功能建议', '希望增加按专业和课程筛选书籍的功能，找教材会方便很多。', '13812340001', 'processed', '感谢建议，已上线专业/课程筛选，欢迎体验。', DATE_SUB(NOW(), INTERVAL 14 DAY));
INSERT IGNORE INTO feedback (user_id, type, content, contact, status, created_at) VALUES (5, '交易纠纷', '买家迟迟不确认收货，希望平台协助处理。', '13812340004', 'pending', DATE_SUB(NOW(), INTERVAL 2 DAY));

-- 审计日志
INSERT IGNORE INTO audit_log (admin_id, action, target_type, target_id, detail, ip, created_at) VALUES (1, 'BOOK_APPROVE', 'BOOK', 2, '审核通过《线性代数（第七版）》', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 10 DAY));
INSERT IGNORE INTO audit_log (admin_id, action, target_type, target_id, detail, ip, created_at) VALUES (1, 'BOOK_REJECT', 'BOOK', 36, '驳回《人类简史：从动物到上帝》：图片不清晰', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 6 DAY));
INSERT IGNORE INTO audit_log (admin_id, action, target_type, target_id, detail, ip, created_at) VALUES (1, 'USER_DISABLE', 'USER', 9, '禁用测试账号 spam001', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 4 DAY));
INSERT IGNORE INTO audit_log (admin_id, action, target_type, target_id, detail, ip, created_at) VALUES (1, 'ANNOUNCEMENT_PUBLISH', 'ANNOUNCEMENT', 2, '发布弹窗公告《双十二校园换书节开始啦》', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 2 DAY));

-- 收货地址
INSERT IGNORE INTO address (user_id, receiver, phone, region, detail, is_default) VALUES (2, '李明', '13812340001', '甘肃省兰州市安宁区', '兰州职业技术学院 3 号宿舍楼 402', 1);
INSERT IGNORE INTO address (user_id, receiver, phone, region, detail, is_default) VALUES (2, '李明', '13812340001', '甘肃省兰州市城关区', '兰州火车站东广场自提点', 0);

-- 登录日志 / 浏览记录
INSERT IGNORE INTO login_log (username, ip, success, message, created_at) VALUES ('xiaoming', '127.0.0.1', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 2 DAY));
INSERT IGNORE INTO login_log (username, ip, success, message, created_at) VALUES ('xiaoming', '127.0.0.1', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 4 DAY));
INSERT IGNORE INTO login_log (username, ip, success, message, created_at) VALUES ('zhangwei', '127.0.0.1', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 6 DAY));
INSERT IGNORE INTO login_log (username, ip, success, message, created_at) VALUES ('xiaoming', '127.0.0.1', 0, '密码错误', DATE_SUB(NOW(), INTERVAL 8 DAY));
INSERT IGNORE INTO book_view_log (user_id, book_id, created_at) VALUES (2, 1, DATE_SUB(NOW(), INTERVAL 1 DAY));
INSERT IGNORE INTO book_view_log (user_id, book_id, created_at) VALUES (2, 6, DATE_SUB(NOW(), INTERVAL 1 DAY));
INSERT IGNORE INTO book_view_log (user_id, book_id, created_at) VALUES (2, 12, DATE_SUB(NOW(), INTERVAL 1 DAY));
INSERT IGNORE INTO book_view_log (user_id, book_id, created_at) VALUES (2, 35, DATE_SUB(NOW(), INTERVAL 1 DAY));

UPDATE `user` SET credit_score=100 WHERE id=1;
