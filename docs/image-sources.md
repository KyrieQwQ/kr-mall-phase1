# 演示商品图片来源

所有图片来自 [Pexels](https://www.pexels.com)，遵循 [Pexels License](https://www.pexels.com/license/)：可免费使用、修改，无需署名；不得转售未修改的图片或暗示原作者背书。

下载日期：2026年11月20日。下载尺寸：宽 900px（CDN 压缩参数 `?auto=compress&cs=tinysrgb&w=900`）。

| 本地文件 | 商品 | 摄影师 | 来源页面 |
|---|---|---|---|
| `plush.jpg` | 毛绒玩偶 | ✌️📸 | https://www.pexels.com/photo/cuddly-teddy-bear-sitting-by-sunny-window-35324158/ |
| `keychain.jpg` | 亚克力钥匙扣 | FOX ^.ᆽ.^= ∫ | https://www.pexels.com/photo/stylish-backpack-with-unique-dark-emoji-keychain-37923462/ |
| `mug.jpg` | 陶瓷马克杯 | Kader D. Kahraman | https://www.pexels.com/photo/close-up-of-a-ceramic-cup-with-a-funny-picture-16985525/ |
| `pillow.jpg` | 抱枕靠垫 | SlipcoverKAS .COM | https://www.pexels.com/photo/cozy-mint-green-sofa-with-white-pillow-in-bright-room-30380609/ |
| `tshirt.jpg` | 联名T恤 | Skylar Kang | https://www.pexels.com/photo/t-6046231/ |
| `bottle.jpg` | 保温杯 | RDNE Stock project | https://www.pexels.com/zh-cn/photo/7764072/ |
| `tote.jpg` | 帆布托特包 | Zariflavin | https://www.pexels.com/nb-no/bilde/flat-lay-av-stilig-tote-bag-og-kaffe-pa-treplattform-35087612/ |
| `badge.jpg` | 金属徽章 | Inga Engele | https://www.pexels.com/zh-tw/photo/6097094/ |
| `cap.jpg` | 棒球帽 | king caplis | https://www.pexels.com/zh-tw/photo/truepa-brothers-18417334/ |
| `socks.jpg` | 中筒袜 | Erwans Socks | https://www.pexels.com/zh-cn/photo/7238948/ |
| `phonestand.jpg` | 手机支架 | COPPERTIST WU | https://www.pexels.com/photo/smartphone-on-a-silver-phone-stand-16003882/ |
| `mousepad.jpg` | 鼠标垫 | Gilmer Diaz Estela | https://www.pexels.com/zh-cn/photo/4172494/ |

## 品牌资产

以下文件由项目方提供，不是 Pexels 素材：

| 文件 | 用途 |
|---|---|
| `brand-mark.png` | 仅品牌标（顶部导航、后台侧栏） |

站点图标（favicon / apple-touch-icon）用 `kr-mark.svg`，见 `frontend/mall/index.html:5-6`。

## 替换说明

- **商品图不入库**：仓库不包含上表 12 张商品图（`public/images/products/` 已在 `.gitignore` 中）。
  需要跑演示数据时，按上表的来源页面自行下载，裁成 800×600 后放到 `frontend/mall/public/images/products/`。
- 缺图时前端各页回退到 `/images/product-placeholder.svg`（`ProductCard.vue:44`、`utils/format.js:3`、
  `Cart.vue:172`、`Compare.vue:71`、`Orders.vue:115`、`ProductDetail.vue:197` 等），购物链路照常可跑。
- 演示图片只由 `data.sql` 引用，生产 profile 不加载 `data.sql`，不会写入生产商品。
- 正式上线时把商品图替换为自有素材，删除本目录图片并同步更新 `data.sql` 中的路径即可。
- 前端 `src/utils/format.js` 的 `FALLBACK_IMAGE` 仍作为图片加载失败时的兜底。
