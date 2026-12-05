# 壓力測試、弱點掃描與滲透測試報告（2026-12-05）

測試對象：commit `3892eb6`（修改前）與本次重構（修改後）。
環境：Windows 11 / Docker Desktop（20 CPU、31 GiB），壓測工具 k6 與受測容器在同一台機器。
每個情境只跑一次，數字適合看量級與趨勢，不是精確的效能承諾。

## 1. 壓力測試

驗收標準（本次自訂）：在 `pod.yaml` 資源限制內不 OOM、2000 併發以下錯誤率 0%。

### 修改前
- 128Mi（原 `pod.yaml` 限制）與 512Mi：**程序被 OOMKilled，無法服務**。
- 原因：JDK 8u282 在此環境沒有依容器限制配置記憶體，最大 Heap 約 7.8 GiB。

### 相同 CPU 比較（1 CPU，各 30 秒，錯誤率皆 0%）

修改前不限記憶體（否則無法執行），修改後限制 512Mi。

| 併發 | 修改前 RPS | 修改後 RPS | 修改前 p95 / p99 (ms) | 修改後 p95 / p99 (ms) |
|---:|---:|---:|---:|---:|
| 20 | 12,152 | 14,181 | 0.9 / 68.8 | 1.4 / 62.7 |
| 50 | 22,736 | 24,161 | 1.4 / 74.5 | 2.2 / 67.7 |
| 200 | 26,475 | 28,522 | 74.7 / 81.4 | 72.3 / 77.0 |
| 1000 | 24,433 | 26,284 | 91.6 / 102.0 | 88.3 / 94.9 |
| 2000 | 26,274 | 25,985 | 102.9 / 179.4 | 104.4 / 120.7 |

吞吐量只有小幅差異；主要改善在記憶體（最高約 2.34 GiB → 229 MiB）、啟動時間（6.5 秒 → 1.1 秒）
與映像大小（961 MB → 432 MB）。

### 修改後，在新的 pod 限制（0.5 CPU / 256Mi）

| 情境 | RPS | 錯誤率 | p95 / p99 (ms) | 記憶體 |
|---|---:|---:|---:|---:|
| 50 併發 30s | 12,187 | 0% | 2.3 / 85.3 | 115 MiB |
| 200 併發 30s | 14,269 | 0% | 87.7 / 90.7 | 127 MiB |
| 1000 併發 30s | 13,198 | 0% | 103.7 / 189.7 | 150 MiB |
| 2000 併發 30s | 18,488 | 0% | 188.8 / 193.8 | 211 MiB |
| 2000 併發 180s（314 萬請求） | 17,450 | 0% | 192.2 / 197.6 | 217 MiB |
| 5000 併發 45s（超載） | 3,649 | 5.48% | 1900 / 6083 | 未 OOM，之後恢復正常 |

- 超過單一實例的連線上限（2500 + 排隊 500）時會出現錯誤與高延遲，需水平擴充。
- 128Mi 在 200 併發時仍會 OOM，因此上限調整為 256Mi。若一定要 128Mi 以下，可評估 GraalVM native image。

## 2. 時間複雜度

應用程式只有一個回傳固定內容的端點，沒有迴圈、查詢或隨資料量成長的運算，原本就是 O(1)，
沒有演算法層面的瓶頸。本次的效能調整屬於常數項與架構面：
移除未使用的 Spring Data REST、頁面只編碼與雜湊一次、支援 ETag / 304、依容器大小設定 JVM 與 Tomcat、使用 AOT cache。

## 3. 弱點掃描

| 工具 | 修改前 | 修改後 |
|---|---|---|
| Trivy 映像（OS 套件，Critical / High / Medium） | 52 / 217 / 186 | 0 / 0 / 0 |
| Trivy 映像（Java jar，含映像內的 Maven 快取） | 41 / 150 / 141 | 0 / 0 / 0 |
| SpotBugs + FindSecBugs | 1 筆資訊性提示 | 0 |
| Semgrep（java、secrets、dockerfile、kubernetes） | 6 | 0 |
| Trivy 設定檢查 | Dockerfile 以 root 執行（High） | 0 |
| Gitleaks（git 歷史） | － | 未發現（掃描當時的 2 個 commit） |

## 4. 滲透測試（僅針對本機容器）

ZAP full scan（主動掃描）：修改前 2 個警告，修改後 0 個警告、0 個失敗。

| 風險 | 問題 | 處理 |
|---|---|---|
| 嚴重 | Spring Boot 2.4.3 / Tomcat 9.0.43 / JDK 8 等已知弱點 | 升級 Spring Boot 4.1.3、Java 25 |
| 高 | CI agent 掛載主機 `/var/run`（含 docker socket） | 移除 |
| 高 | Pod 額外給予 `NET_ADMIN`、`SYS_TIME` | 移除 |
| 高 | 容器以 root 執行，執行映像含完整 Maven | 多階段建置、JRE Alpine、UID 10001 |
| 中 | CI agent 以 root 執行、使用 hostPath 快取 | 非 root、唯讀根檔案系統、emptyDir |
| 中 | `/profile` 由未使用的 Spring Data REST 對外開放 | 移除相依 |
| 中 | 缺少安全標頭；HTML 以 `text/plain` 回應 | 新增 `SecurityHeadersFilter`、修正 Content-Type |
| 可用性 | 記憶體不受控導致 OOM | JVM 與 Tomcat 容量設定 |

其他驗證：路徑穿越嘗試回 400；超大標頭回 400；偽造 `Origin` / `X-Forwarded-Host` 未被反射；
1000 條半開連線期間服務仍正常回應，15 秒內全部被伺服器關閉。

仍保留的低風險項目：Tomcat 的 400 錯誤頁不帶安全標頭；直接存取 `/error` 回 500（不含內部資訊）。

## 5. 未驗證與後續事項

- OWASP Dependency-Check 未執行（需要 NVD API key）；本次以 Trivy 做相依套件掃描。
- Jenkins pipeline 與 Kubernetes manifest 未在實際叢集執行。CI 建置僅以 Docker 模擬非 root、唯讀根檔案系統。
- `docker-tools`、`trufflehog`、`licensefinder` 映像仍未固定版本，且目前沒有 pipeline 階段使用；
  改為非 root 後，啟用前需實際測試。`docker-tools` 若要建置映像，建議使用 rootless 建置工具，不要掛回 docker socket。
- CI 的 Maven 快取改為 emptyDir，每個新 agent pod 會重新下載相依套件。
- `mvnw` 指向的 Maven 版本已更新，但 wrapper 本身未實際執行驗證。
- `doc/dependency_decisions.yml` 的版本核准清單未隨升級更新。
- TLS / HSTS 假設由 ingress 處理。
