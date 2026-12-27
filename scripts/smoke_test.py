#!/usr/bin/env python3
"""端到端冒烟测试：真实 HTTP 调用，覆盖注册-发布-审核-下单-支付-发货-轨迹-售后-实名-隐私-后台统计。

用法：
    python3 scripts/smoke_test.py [base_url]
默认 base_url = http://127.0.0.1:8080
退出码 0 表示全部通过；失败时打印失败步骤并以非 0 退出。
"""
import json
import sys
import time
import urllib.error
import urllib.request

BASE = (sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8080").rstrip("/")
STAMP = str(int(time.time()))
RESULTS = []


def call(method, path, token=None, body=None, expect=200, headers=None):
    url = BASE + path
    data = None if body is None else json.dumps(body).encode()
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    req.add_header("Accept-Language", "zh-CN")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    for k, v in (headers or {}).items():
        req.add_header(k, v)
    try:
        with urllib.request.urlopen(req, timeout=20) as resp:
            raw = resp.read().decode("utf-8")
            status = resp.status
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8")
        status = e.code
    try:
        payload = json.loads(raw) if raw else {}
    except json.JSONDecodeError:
        payload = {"raw": raw[:200]}
    if status != expect:
        raise AssertionError(f"{method} {path} -> HTTP {status}, expected {expect}: {raw[:300]}")
    return payload, status


def step(name, fn):
    try:
        detail = fn()
        RESULTS.append((name, True, detail))
        print(f"[PASS] {name}: {detail}")
    except Exception as e:  # noqa: BLE001
        RESULTS.append((name, False, str(e)))
        print(f"[FAIL] {name}: {e}")
        raise


def main():
    ctx = {}

    def register_and_login(prefix, phone):
        call("POST", "/api/verification/sms", body={"phone": phone, "scene": "register"})
        body = {
            "username": f"{prefix}{STAMP[-6:]}",
            "password": "Smoke@123456",
            "nickname": prefix,
            "phone": phone,
            "smsCode": "123456",
            "email": f"{prefix}_{STAMP}@example.com",
            "acceptTerms": True,
        }
        payload, _ = call("POST", "/api/user/register", body=body)
        return payload["data"]["token"], payload["data"]["user"]["id"]

    def login_admin():
        payload, _ = call("POST", "/api/user/login",
                          body={"username": "admin", "password": "Admin@123456"})
        return payload["data"]["token"]

    step("admin login", lambda: ctx.setdefault("admin", login_admin()) and "ok")

    def create_seller():
        token, uid = register_and_login("smk_s_", "139" + STAMP[-8:])
        ctx["seller_token"], ctx["seller_id"] = token, uid
        return f"seller #{uid}"

    step("register seller", create_seller)

    def create_buyer():
        token, uid = register_and_login("smk_b_", "138" + STAMP[-8:])
        ctx["buyer_token"], ctx["buyer_id"] = token, uid
        return f"buyer #{uid}"

    step("register buyer", create_buyer)

    def publish_and_approve():
        payload, _ = call("POST", "/api/book", token=ctx["seller_token"], body={
            "title": f"冒烟测试教材 {STAMP}",
            "author": "Smoke Tester",
            "isbn": "9787111111111",
            "publisher": "测试出版社",
            "major": "计算机",
            "course": "软件测试",
            "originalPrice": 59.00,
            "price": 19.90,
            "conditionLevel": 4,
            "categoryId": 10,
            "description": "端到端冒烟测试用书，仅用于验证流程。",
            "images": [],
        })
        book_id = payload["data"]
        call("PUT", f"/api/admin/books/{book_id}/audit", token=ctx["admin"],
             body={"action": "approve"})
        ctx["book_id"] = book_id
        return f"book #{book_id} approved"

    step("publish + admin approve book", publish_and_approve)

    def add_address():
        payload, _ = call("POST", "/api/addresses", token=ctx["buyer_token"], body={
            "receiver": "冒烟买家",
            "phone": "138" + STAMP[-8:],
            "region": "上海市 杨浦区",
            "detail": "四平路 1239 号 1 号楼 101",
            "isDefault": True,
        })
        ctx["address_id"] = payload["data"]["id"]
        return f"address #{ctx['address_id']}"

    step("create default address", add_address)

    def create_order():
        payload, _ = call("POST", "/api/orders/batch", token=ctx["buyer_token"], body={
            "bookIds": [ctx["book_id"]],
            "remark": "冒烟测试下单",
        })
        order = payload["data"][0]
        assert order["receiverName"] == "冒烟买家", "order should snapshot address"
        ctx["order_id"] = order["id"]
        ctx["amount"] = order["amount"]
        return f"order #{order['id']} snapshot={order['receiverName']}"

    step("create order with address snapshot", create_order)

    def pay_order():
        payload, _ = call("POST", "/api/payments", token=ctx["buyer_token"],
                          body={"orderId": ctx["order_id"], "channel": "mock"})
        payment_no = payload["data"]["paymentNo"]
        assert payload["data"]["payUrl"], "payUrl missing"
        call("POST", "/api/payments/mock/pay", token=ctx["buyer_token"],
             body={"paymentNo": payment_no})
        detail, _ = call("GET", f"/api/orders/{ctx['order_id']}", token=ctx["buyer_token"])
        assert detail["data"]["status"] == "paid", detail["data"]["status"]
        ctx["payment_no"] = payment_no
        return f"payment {payment_no} -> paid"

    step("mock cashier payment", pay_order)

    def ship_and_track():
        call("POST", f"/api/orders/{ctx['order_id']}/ship", token=ctx["seller_token"],
             body={"carrierCode": "mock"})
        payload, _ = call("GET", f"/api/orders/{ctx['order_id']}/tracking",
                          token=ctx["buyer_token"])
        tracks = payload["data"]["tracks"]
        assert tracks, "tracking list empty"
        ctx["tracking_no"] = payload["data"]["trackingNo"]
        return f"{payload['data']['carrierName']} {ctx['tracking_no']} tracks={len(tracks)}"

    step("seller ship + buyer tracking", ship_and_track)

    def after_sale_flow():
        payload, _ = call("POST", "/api/after-sales", token=ctx["buyer_token"], body={
            "orderId": ctx["order_id"],
            "type": "refund_only",
            "reasonCode": "damaged",
            "description": "冒烟测试：书籍破损申请退款",
            "amount": ctx["amount"],
        })
        as_id = payload["data"]["id"]
        call("POST", f"/api/after-sales/{as_id}/seller-handle", token=ctx["seller_token"],
             body={"action": "approve", "reply": "同意退款"})
        detail, _ = call("GET", f"/api/after-sales/{as_id}", token=ctx["buyer_token"])
        assert detail["data"]["status"] == "refunded", detail["data"]["status"]
        return f"after-sale #{as_id} refunded {detail['data'].get('refundNo')}"

    step("after-sale refund", after_sale_flow)

    def verification():
        phone = "138" + STAMP[-8:]
        call("POST", "/api/verification/sms", body={"phone": phone, "scene": "realname"})
        payload, _ = call("POST", "/api/verification/real-name", token=ctx["buyer_token"], body={
            "realName": "冒烟测试",
            "idNo": "31010119900101" + STAMP[-4:],
            "phone": phone,
            "smsCode": "123456",
        })
        assert payload["data"]["status"] == "verified", payload["data"]["status"]
        return f"real-name verified, idNo={payload['data']['idNo']}"

    step("sms + real-name verification", verification)

    def privacy():
        call("POST", "/api/privacy/consents", token=ctx["buyer_token"], body={
            "policyType": "privacy", "policyVersion": "2026-01", "accept": True,
        })
        task, _ = call("POST", "/api/privacy/export", token=ctx["buyer_token"])
        request_id = task["data"]["id"]
        status = "pending"
        for _ in range(50):
            detail, _ = call("GET", f"/api/privacy/export/{request_id}", token=ctx["buyer_token"])
            status = detail["data"]["status"]
            if status in ("completed", "failed"):
                break
            time.sleep(0.2)
        assert status == "completed", f"export status={status}"
        raw, _ = call("GET", f"/api/privacy/export/{request_id}/download", token=ctx["buyer_token"])
        data = raw if isinstance(raw, dict) else json.loads(raw)
        assert "account" in data and "orders" in data and "loginLogs" in data
        return f"export keys={sorted(data.keys())[:4]}..."

    step("privacy consent + export", privacy)

    def admin_stats():
        payload, _ = call("GET", "/api/admin/statistics", token=ctx["admin"])
        data = payload["data"]
        assert "pendingAfterSales" in data and "pendingReports" in data
        return f"users={data['userCount']} orders={data['orderCount']} pendingReports={data['pendingReports']}"

    step("admin statistics", admin_stats)

    def trace_header():
        req = urllib.request.Request(BASE + "/api/book/hot?limit=1")
        with urllib.request.urlopen(req, timeout=10) as resp:
            trace = resp.headers.get("X-Trace-Id")
        assert trace, "X-Trace-Id missing"
        return f"X-Trace-Id={trace}"

    step("traceId response header", trace_header)

    print("\nALL %d STEPS PASSED" % len(RESULTS))


if __name__ == "__main__":
    try:
        main()
    except Exception:
        print("\nSMOKE TEST FAILED")
        sys.exit(1)
