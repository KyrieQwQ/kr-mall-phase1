# -*- coding: utf-8 -*-
"""KR 商城端到端冒烟脚本。

对运行中的开发栈跑一遍买家主链路：注册 → 登录 → 浏览频道 → 选规格 → 加购
→ 建地址 → 结算 → 支付 → 退款 → 取消订单，并核对库存回补。

用法（在 Docker 里跑，宿主不需要 Python 依赖）：
    docker compose --profile tools run --rm backend-test python3 /workspace/../tools/e2e_smoke.py

或者在本机（要求能访问 http://127.0.0.1:28088）：
    python backend/tools/e2e_smoke.py
"""
import json
import sys
import urllib.error
import urllib.request
import uuid

BASE = "http://127.0.0.1:28088"


def call(method, path, body=None, token=None, request_id=None):
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    if request_id:
        req.add_header("X-Request-Id", request_id)
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            return json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as err:
        payload = err.read().decode("utf-8")
        try:
            return json.loads(payload)
        except json.JSONDecodeError:
            return {"code": err.code, "message": payload}


def expect(ok, label, detail=""):
    mark = "OK  " if ok else "FAIL"
    print(f"[{mark}] {label}{(' — ' + detail) if detail else ''}")
    if not ok:
        sys.exit(1)


def main():
    username = "smoke_" + uuid.uuid4().hex[:8]

    reg = call("POST", "/api/auth/register", {
        "username": username, "password": "Passw0rd!", "nickname": "冒烟用户", "role": "USER"
    })
    expect(reg.get("code") == 200, "注册买家账号", username)

    login = call("POST", "/api/auth/login", {"username": username, "password": "Passw0rd!"})
    expect(login.get("code") == 200, "登录拿到 token")
    token = login["data"]["token"]

    cats = call("GET", "/api/categories")
    expect(cats.get("code") == 200 and cats["data"], "读取两级分类树",
           f"{len(cats['data'])} 个一级频道")
    channel = next((c for c in cats["data"] if c["productCount"] > 0), cats["data"][0])

    listing = call("GET", f"/api/products?category={channel['slug']}&size=5")
    expect(listing.get("code") == 200 and listing["data"]["content"], "频道页有商品",
           f"{channel['name']} 共 {listing['data']['totalElements']} 件")

    facets = call("GET", f"/api/products/facets?category={channel['slug']}")
    expect(facets.get("code") == 200, "筛选面板可用")

    pid = listing["data"]["content"][0]["id"]
    detail = call("GET", f"/api/products/{pid}")
    expect(detail.get("code") == 200, "商品详情带规格与 SKU")
    product = detail["data"]
    expect(bool(product["specs"]), "商品有规格组", f"{[s['name'] for s in product['specs']]}")
    sku = product["skus"][0]
    stock_before = sku["stock"]

    add = call("POST", "/api/cart", {"skuId": sku["id"], "quantity": 2}, token)
    expect(add.get("code") == 200, "加入购物车（按 SKU）")

    cart = call("GET", "/api/cart", token=token)
    expect(cart.get("code") == 200 and cart["data"], "购物车有 1 条",
           f"规格 {cart['data'][0]['specText']}")

    addr = call("POST", "/api/user-actions/addresses", {
        "receiver": "冒烟收货人", "phone": "13800000000", "detail": "测试地址 1 号", "isDefault": True
    }, token)
    expect(addr.get("code") == 200, "新增收货地址")

    checkout = call("POST", "/api/orders/checkout", {"addressId": addr["data"]["id"]},
                    token, str(uuid.uuid4()))
    expect(checkout.get("code") == 200 and checkout["data"]["orders"], "结算生成订单")
    order = checkout["data"]["orders"][0]
    order_id = order["id"]
    expect(order["items"][0]["skuSpecText"] == sku["specText"], "订单明细带规格快照",
           order["items"][0]["skuSpecText"])

    after_checkout = call("GET", f"/api/products/{pid}")
    sku_after = next(s for s in after_checkout["data"]["skus"] if s["id"] == sku["id"])
    expect(sku_after["stock"] == stock_before - 2, "库存只扣了被买的那一个 SKU",
           f"{stock_before} → {sku_after['stock']}")

    paid = call("POST", f"/api/orders/pay/{order_id}", None, token)
    expect(paid.get("code") == 200, "模拟支付成功")

    refund = call("POST", f"/api/orders/{order_id}/refund", {"reason": "冒烟测试"}, token)
    expect(refund.get("code") == 200, "提交退款申请")

    orders = call("GET", "/api/orders", token=token)
    expect(orders.get("code") == 200 and orders["data"]["content"], "订单列表可见",
           orders["data"]["content"][0]["statusLabel"])

    # 第二次同商品下单后取消，验证取消回补
    call("POST", "/api/cart", {"skuId": sku["id"], "quantity": 1}, token)
    checkout2 = call("POST", "/api/orders/checkout", {"addressId": addr["data"]["id"]},
                     token, str(uuid.uuid4()))
    order2 = checkout2["data"]["orders"][0]
    cancelled = call("POST", f"/api/orders/{order2['id']}/cancel", None, token)
    expect(cancelled.get("code") == 200, "取消未支付订单")

    final = call("GET", f"/api/products/{pid}")
    sku_final = next(s for s in final["data"]["skus"] if s["id"] == sku["id"])
    expect(sku_final["stock"] == stock_before - 2, "取消后库存精确回补",
           f"当前 {sku_final['stock']}，应为 {stock_before - 2}")

    print("\n全部通过：注册 → 浏览 → 选规格 → 加购 → 结算 → 支付 → 退款 / 取消 链路可用。")


if __name__ == "__main__":
    main()
