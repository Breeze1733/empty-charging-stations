# 大学城充电桩监测

为华工大学城校区 C15 充电桩定制的实时空闲监测工具，手机打开 App 即可随时查看各个充电桩空闲插口数。

> 兼容提示：目前仅支持 Android 安卓手机，iOS 暂时未兼容。

---

## 使用指南（安装即用）

1. 在安卓手机上下载并安装 [ChargingStationMonitor-v1.0.0.apk](https://github.com/Breeze1733/empty-charging-stations/releases/download/v1.0.0/ChargingStationMonitor-v1.0.0.apk)（手机 App，约 5.2MB）；
2. 打开 App 即可直接使用！已内置 C15 充电桩默认 Token，无需任何配置，安装即用；
3. **视图切换**：顶栏右上角设有“切换视图”文字按钮，支持在“真实走廊地图视图”与“电桩卡片列表视图”之间无缝切换；
4. **实时状态查看**：
   - 绿色方块：插口空闲可用（例如“2-12 空闲”）；
   - 灰色方块：插口已被占用（例如“3-01 占用”）；
5. 随时下拉屏幕或点击右上角刷新按钮即可获取 1~4 号电桩（共 48 个插口）的最新空闲状态。

---

## 常见问题

- **Q: 手机 App 提示“Token 已失效”？**  
  A: v1.1.0 起 App 会自动从远程配置拉取最新 Token 并自修复，一般重启 App 或点击失效横幅即可恢复；仍无法恢复时请联系作者的邮箱 h719860137@gmail.com。

- **Q: 支持监控哪些充电桩？**  
  A: 本工具针对华南理工大学大学城校区 C15 网点（包含 1号、2号、3号、4号充电桩，共 48 个充电插口）进行实时精准监控。（还想要支持更多可用自己对着源代码改，我只用这48个所以就不看其他的了）

---

## 相关链接

- [GitHub Releases 页面 (查看所有版本发布)](https://github.com/Breeze1733/empty-charging-stations/releases/latest)
- 免责声明：本工具仅供华南理工大学师生个人方便充电查询交流使用，不包含任何商业行为。

---

## 维护说明（作者）

远程配置与应用内更新由仓库根目录的 `config/app_config.json` 驱动，App 启动时自动拉取（6 小时缓存，检测到 Token 失效时强制刷新）：

- **Token 失效**：用 `script/` 下的脚本获取新 Token 后，只改 `app_config.json` 的 `token` 与 `token_updated_at` 并提交，用户下次打开 App 即自动生效，无需发版。
- **发布新版本**：递增 `app/build.gradle` 的 `versionCode`/`versionName`，打包签名后发布到 GitHub Releases，再把 `app_config.json` 的 `latest_version_code`、`latest_version_name`、`apk_url`、`update_notes` 更新为新版信息；旧版 App 会弹窗提示并在应用内下载安装。`force_update` 设为 `true` 时弹窗不可取消。
- 拉取失败时 App 静默回退到本地缓存或内置 Token，不影响正常使用。
