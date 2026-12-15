# 公交本地库 v1

[可执行建表 SQL](../app/src/main/assets/sql/001.sql) 同时是应用初始化脚本。

```mermaid
erDiagram
    bus_routes ||--o{ route_stops : "按方向和站序"
    bus_stops ||--o{ route_stops : "途经"
    bus_routes ||--o| favorite_routes : "收藏"
    bus_stops ||--o| favorite_stops : "收藏"
    search_history {
        integer id PK
        text city
        text kind
        text keyword
        integer searched_at
    }
```

## 查询与约束审查

- city 为稳定城市代码，source 为供应商标识。两者参与所有公交实体的主键和外键，禁止跨城市或来源关联。线路键还包含 route_id 和 direction，站点键还包含 stop_id。高德适配层首次从起终点拼接方向键，缺失时使用线路名。按已收藏线路刷新详情时沿用原键。新搜索若返回更名后的端点，可能产生不同的方向键。
- 路线详情按主键定位，关联表按从 0 开始的 position 排序，重复站点合法。反查途经线路用站点索引和 DISTINCT。刷新完整线路在同一事务里更新实体并替换站序，不对父表执行 REPLACE。
- 按城市和来源限定范围后，对名称和编号做字面子串匹配。此查询会扫描该范围，适合首版城市缓存。坐标成对可空，单位为度，坐标系由来源适配层统一，未转换前不能跨来源计算距离。
- updated_at、created_at 和 searched_at 均为 Unix 毫秒。站序沿用所属线路更新时间。首末班时间和票价保留展示文本，缺失为 NULL。拒绝旧快照覆盖新数据，但允许校正设备时间回拨后出现的未来时间戳。
- 收藏页通过 favorites(network) 在同一个 SQLite 事务内读取线路与站点。单独查询收藏站点仍可用于换乘选站。写入和后续刷新是两次操作，刷新失败时应重新读取。
- 本地查询可以被新输入取消。只有完成并发布结果的请求才进入历史写入流程，成功的空结果也会记录。历史写入、删除和刷新通过同一 SearchViewModel 的互斥锁串行执行。首页使用 LIMIT 3，完整记录按需加载。
- 收藏表复用实体主键，按收藏时间倒序，外键限制误删已收藏实体。清理缓存时须保留收藏及所需关联。历史独立于供应商，按城市、类型和去除首尾空白的关键词去重，重复搜索更新时刻。清空只作用于指定城市。
- 首版没有旧版本。后续保留原脚本，追加 002.sql 等连续迁移，每条语句以分号结尾，语句内部不得出现分号。SQLiteOpenHelper 负责事务，缺少脚本或执行失败则回滚，拒绝破坏性降级。
