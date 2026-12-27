package com.campus.bookmarket;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * V7 → V8/V9 升级测试：在独立库中构造历史重复数据，验证 preflight 回调清理后
 * V8 的唯一索引、V11 的实名 HMAC 唯一索引都能顺利创建。
 *
 * <p>需要具备建库/建表权限的账号（CI 用 root）；本地缺少权限时自动跳过。</p>
 */
class MigrationUpgradeTest {

    private static final String HOST = env("TEST_DB_HOST", "127.0.0.1");
    private static final String PORT = env("TEST_DB_PORT", "3306");
    private static final String DB = env("TEST_DB_UPGRADE_NAME", "bookmarket_upgrade_test");
    private static final String USER = env("TEST_DB_UPGRADE_USER", env("TEST_DB_USER", "bookmarket_test"));
    private static final String PASSWORD = env("TEST_DB_UPGRADE_PASSWORD",
            env("TEST_DB_PASSWORD", "BookMarket@Test2026"));

    @Test
    void legacySchemaWithDuplicateDataUpgradesToLatest() throws Exception {
        ensureDatabase();
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:mysql://" + HOST + ":" + PORT + "/" + DB
                        + "?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai"
                        + "&useSSL=false&allowPublicKeyRetrieval=true", USER, PASSWORD);
        JdbcTemplate jdbc = new JdbcTemplate(ds);
        try {
            jdbc.queryForObject("SELECT 1", Integer.class);
        } catch (Exception e) {
            Assumptions.abort("升级测试库不可用（" + DB + "）：" + e.getMessage());
        }

        Flyway flywayV7 = flyway(ds, jdbc, "7");
        flywayV7.clean();
        flywayV7.migrate();

        jdbc.update("INSERT INTO `user`(username,password,nickname,phone,role,status,credit_score,"
                + "token_version,deleted) VALUES('legacy1','pwd','历史1','13911112222','USER',1,60,0,0)");
        jdbc.update("INSERT INTO `user`(username,password,nickname,phone,role,status,credit_score,"
                + "token_version,deleted) VALUES('legacy2','pwd','历史2','13911112222','USER',1,60,0,0)");
        jdbc.update("INSERT INTO `user`(username,password,nickname,phone,role,status,credit_score,"
                + "token_version,deleted) VALUES('legacy3','pwd','历史3','','USER',1,60,0,0)");
        jdbc.update("INSERT INTO `payment_order`(payment_no,order_id,buyer_id,amount,channel,status,"
                + "provider_trade_no,expire_at) VALUES('PAY-LEGACY-1',1,1,10,'mock','created','TRADE-DUP',NOW())");
        jdbc.update("INSERT INTO `payment_order`(payment_no,order_id,buyer_id,amount,channel,status,"
                + "provider_trade_no,expire_at) VALUES('PAY-LEGACY-2',2,1,10,'mock','created','TRADE-DUP',NOW())");
        jdbc.update("INSERT INTO `refund_order`(refund_no,payment_id,order_id,after_sale_id,buyer_id,amount,status) "
                + "VALUES('RF-LEGACY-1',1,1,1,1,10,'failed')");
        jdbc.update("INSERT INTO `refund_order`(refund_no,payment_id,order_id,after_sale_id,buyer_id,amount,status) "
                + "VALUES('RF-LEGACY-2',1,1,1,1,10,'failed')");
        jdbc.update("INSERT INTO `real_name_verification`(user_id,real_name,id_no_masked,id_no_hash,status,channel) "
                + "VALUES(1,'张三','110***********1234','legacy-sha256','verified','mock')");
        jdbc.update("UPDATE `user` SET real_name_status='verified' WHERE id=1");
        // 同一订单三张活跃支付单（历史脏数据），验证 V10 只保留一张。
        for (int i = 0; i < 3; i++) {
            jdbc.update("INSERT INTO `payment_order`(payment_no,order_id,buyer_id,amount,channel,status,expire_at) "
                            + "VALUES(?,7,1,10,'mock',?,NOW())",
                    "PAY-MULTI-" + i, i == 1 ? "paying" : "created");
        }
        // 订单 6 已有一张成功支付，另有残留活跃支付单，V10 应关闭残留。
        jdbc.update("INSERT INTO `payment_order`(payment_no,order_id,buyer_id,amount,channel,status,"
                + "provider_trade_no,expire_at) VALUES('PAY-OK-6',6,1,10,'mock','success','TRADE-OK-6',NOW())");
        jdbc.update("INSERT INTO `payment_order`(payment_no,order_id,buyer_id,amount,channel,status,expire_at) "
                + "VALUES('PAY-DUP-6',6,1,10,'mock','created',NOW())");
        // 订单 6 已支付：V10 需要把实际入账支付单号回填到 orders.pay_payment_no。
        jdbc.update("INSERT INTO `orders`(id,order_no,buyer_id,seller_id,book_id,book_title,amount,status,version) "
                + "VALUES(6,'ORD-LEGACY-6',1,2,1,'历史订单',10,'paid',0)");

        // 同一订单两条 success（历史重复入账）：升级时只保留最早一条，另一条转待对账。
        jdbc.update("INSERT INTO `orders`(id,order_no,buyer_id,seller_id,book_id,book_title,amount,status,version) "
                + "VALUES(8,'ORD-LEGACY-8',1,2,1,'重复成功订单',20,'paid',0)");
        jdbc.update("INSERT INTO `payment_order`(payment_no,order_id,buyer_id,amount,channel,status,"
                + "provider_trade_no,expire_at) VALUES('PAY-SUCC-8A',8,1,20,'mock','success','TRADE-8A',NOW())");
        jdbc.update("INSERT INTO `payment_order`(payment_no,order_id,buyer_id,amount,channel,status,"
                + "provider_trade_no,expire_at) VALUES('PAY-SUCC-8B',8,1,20,'mock','success','TRADE-8B',NOW())");

        flyway(ds, jdbc, "9").migrate();

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM `user` WHERE phone='13911112222'", Integer.class))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM `user` WHERE phone='' OR phone IS NULL", Integer.class))
                .isGreaterThanOrEqualTo(2);
        assertThat(indexCount(jdbc, "user", "uk_phone")).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM `payment_order` WHERE provider_trade_no='TRADE-DUP'",
                Integer.class)).isEqualTo(1);
        assertThat(indexCount(jdbc, "payment_order", "uk_provider_trade_no")).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM `refund_order` WHERE payment_id=1 AND after_sale_id=1",
                Integer.class)).isEqualTo(1);
        assertThat(indexCount(jdbc, "refund_order", "uk_payment_after_sale")).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT IS_NULLABLE FROM information_schema.columns WHERE "
                + "table_schema=DATABASE() AND table_name='real_name_verification' AND column_name='id_no_hash'",
                String.class)).isEqualTo("YES");
        assertThat(indexCount(jdbc, "real_name_verification", "idx_id_no_hmac")).isEqualTo(1);

        // 在 V11 唯一索引建立前构造重复 HMAC，验证升级时能去重而不阻塞迁移。
        jdbc.update("INSERT INTO `real_name_verification`(user_id,real_name,id_no_masked,id_no_hmac,status,channel) "
                + "VALUES(2,'李四','110***********2222','dup-hmac','verified','mock')");
        jdbc.update("INSERT INTO `real_name_verification`(user_id,real_name,id_no_masked,id_no_hmac,status,channel) "
                + "VALUES(3,'王五','110***********3333','dup-hmac','verified','mock')");

        flyway(ds, jdbc, "11").migrate();

        assertThat(jdbc.queryForObject("SELECT status FROM `real_name_verification` WHERE user_id=1", String.class))
                .isEqualTo("reverify_required");
        assertThat(jdbc.queryForObject("SELECT real_name_status FROM `user` WHERE id=1", String.class))
                .isEqualTo("unverified");
        assertThat(indexCount(jdbc, "real_name_verification", "uk_id_no_hmac")).isEqualTo(1);

        flyway(ds, jdbc, "13").migrate();

        // V10：活跃支付单唯一列与索引、订单入账支付单号列。
        assertThat(columnCount(jdbc, "payment_order", "active_order_id")).isEqualTo(1);
        assertThat(indexCount(jdbc, "payment_order", "uk_active_order")).isEqualTo(1);
        assertThat(columnCount(jdbc, "orders", "pay_payment_no")).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM `payment_order` WHERE order_id=7 "
                + "AND status IN ('created','paying')", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM `payment_order` WHERE order_id=6 "
                + "AND status IN ('created','paying')", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM `payment_order` WHERE order_id=6 AND status='success'",
                Integer.class)).isEqualTo(1);
        // V12：旧的无盐 SHA-256 全部清空。
        assertThat(jdbc.queryForObject("SELECT id_no_hash FROM `real_name_verification` WHERE user_id=1",
                String.class)).isNull();
        // V11：重复 HMAC 只保留一条，其余置空 + 待重新认证。
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM `real_name_verification` WHERE id_no_hmac='dup-hmac'",
                Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM `real_name_verification` WHERE user_id IN (2,3) "
                + "AND id_no_hmac IS NULL AND status='reverify_required'", Integer.class)).isEqualTo(1);
        // V10：已支付订单的入账支付单号必须回填，而不是只建列。
        assertThat(jdbc.queryForObject("SELECT pay_payment_no FROM `orders` WHERE id=6", String.class))
                .isEqualTo("PAY-OK-6");
        // 同一订单第二条活跃支付单必须被 uk_active_order 拒绝（代码层条件插入 + DB 唯一键双保险）。
        assertThatThrownBy(() -> jdbc.update("INSERT INTO `payment_order`(payment_no,order_id,buyer_id,amount,"
                        + "channel,status,expire_at) VALUES('PAY-EXTRA-7',7,1,10,'mock','created',NOW())"))
                .isInstanceOf(DataIntegrityViolationException.class);
        // V13/preflight：同一订单多条 success 只保留最早一条，其余转 needs_reconcile 且不占活跃位。
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM `payment_order` WHERE order_id=8 AND status='success'",
                Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT status FROM `payment_order` WHERE payment_no='PAY-SUCC-8B'",
                String.class)).isEqualTo("needs_reconcile");
        assertThat(jdbc.queryForObject("SELECT fail_reason FROM `payment_order` WHERE payment_no='PAY-SUCC-8B'",
                String.class)).isEqualTo("duplicate_success_needs_reconcile");
        assertThat(jdbc.queryForObject("SELECT active_order_id FROM `payment_order` WHERE payment_no='PAY-SUCC-8B'",
                Long.class)).isNull();
        assertThat(jdbc.queryForObject("SELECT active_order_id FROM `payment_order` WHERE payment_no='PAY-SUCC-8A'",
                Long.class)).isEqualTo(8L);
        // 回填只能指向保留的那条 success，而不是被转对账的重复单。
        assertThat(jdbc.queryForObject("SELECT pay_payment_no FROM `orders` WHERE id=8", String.class))
                .isEqualTo("PAY-SUCC-8A");
    }

    private Flyway flyway(DriverManagerDataSource ds, JdbcTemplate jdbc, String version) {
        return Flyway.configure()
                .dataSource(ds)
                .locations("classpath:db/migration")
                .cleanDisabled(false)
                .target(MigrationVersion.fromVersion(version))
                .load();
    }

    private void ensureDatabase() {
        String serverUrl = "jdbc:mysql://" + HOST + ":" + PORT
                + "/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai";
        try (Connection connection = DriverManager.getConnection(serverUrl, USER, PASSWORD);
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE IF NOT EXISTS `" + DB
                    + "` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        } catch (SQLException e) {
            // 没有建库权限时，若库已由管理员创建，后续连接仍可继续。
            try (Connection ignored = DriverManager.getConnection("jdbc:mysql://" + HOST + ":" + PORT + "/" + DB
                    + "?useSSL=false&allowPublicKeyRetrieval=true", USER, PASSWORD)) {
                // 数据库可用，继续执行。
            } catch (SQLException ex) {
                Assumptions.abort("缺少升级测试库权限（" + DB + "）：" + e.getMessage());
            }
        }
    }

    private int indexCount(JdbcTemplate jdbc, String table, String index) {
        Integer count = jdbc.queryForObject("SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics "
                + "WHERE table_schema=DATABASE() AND table_name=? AND index_name=?", Integer.class, table, index);
        return count == null ? 0 : count;
    }

    private int columnCount(JdbcTemplate jdbc, String table, String column) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.columns "
                + "WHERE table_schema=DATABASE() AND table_name=? AND column_name=?", Integer.class, table, column);
        return count == null ? 0 : count;
    }

    private static String env(String key, String defaultValue) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
