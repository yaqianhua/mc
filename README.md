# 磐石重裝機甲（Minecraft 26.3 / Fabric）

## 編譯

需要 JDK 25 與網路，第一次會下載 Minecraft。

- Windows：`gradlew.bat build`；macOS / Linux：`./gradlew build`
- 直接進遊戲測試：把 `build` 換成 `runClient`
- 沒有電腦：推到 GitHub，Actions 會自動編譯，完成後下載 Artifacts

成品是 `build/libs/panshi-mech-1.3.0.jar`（不是 `-sources`），和 Fabric API 一起放進 `mods`。多人遊戲時，伺服器和每位玩家都要裝。

## 操作

| 動作 | 按鍵 |
| --- | --- |
| 放出機甲 | 手拿「磐石機甲核心」對地面按右鍵 |
| 開艙 | 對機甲按右鍵 |
| 進艙 | 從背後走進去，或再按一次右鍵 |
| 關上空艙 | 潛行＋右鍵 |
| 下車 | 潛行鍵 |
| 修理 | 手拿鐵錠按右鍵，每個恢復 15 |
| 跳躍 | 空白鍵 |
| 噴射 | 離地後繼續按住空白鍵；按住前進會加速 |
| 12 連裝機砲 | 按住右鍵，每 1.5 秒齊射 12 發，會打碎石頭和礦石 |
| 旋轉機槍 | 切換後按住右鍵，先轉動約半秒再連射 |
| 切換機砲／旋轉機槍 | V |
| 左手攻擊 | 左鍵（可按住） |
| 切換動力拳／鏈鋸刃 | R |
| 發射肩載飛彈 | G，一次打完彈艙，之後自動裝填 |
| 切換第一／第三人稱 | F5 |

飛彈爆炸會破壞方塊，別在自己的建築旁邊發射。不想破壞方塊時，把 `MissileEntity.java` 裡的 `ExplosionInteraction.TNT` 改成 `ExplosionInteraction.NONE`。

R、V、G 可在控制設定更改。駕駛時右鍵是開火，所以不能吃東西、放方塊或開箱子。

核心取得：創造模式「工具」類分頁、`/give @s panshi_mech:mech_core`，或合成
（I 鐵方塊、D 鑽石、P 活塞、R 紅石方塊）：`IDI` / `PRP` / `IDI`

## 想調整

| 要改什麼 | 檔案 |
| --- | --- |
| 血量、速度、噴射、機砲、飛彈裝填與鎖定 | `src/main/java/com/panshi/mech/MechEntity.java` 最上面的數字 |
| 飛彈威力、速度、轉彎 | `src/main/java/com/panshi/mech/MissileEntity.java` 最上面的數字 |
| 動畫 | `src/client/java/com/panshi/mech/client/MechModel.java` |
| 座艙介面 | `src/client/java/com/panshi/mech/client/CockpitHud.java` |
| 塗裝 | `src/main/resources/assets/panshi_mech/textures/entity/mech.png` |
