# ZhiKu 严重问题修正版说明

本版本重点修复了安全、消息队列和文档处理状态方面的问题。代码中保留了“原错误代码 / 为什么改 / 改完后”的中文备注，方便学习和对照。

## 1. JWT 鉴权
- 修复 OPTIONS 判断错误。
- 修复 `validateToken=true` 时反而抛出异常的反向判断。
- 真正注册 `JwtInterceptor`。
- 支持 `Authorization: Bearer <token>`。
- 验证通过后把 `userId` 放入 request attribute。

## 2. 多用户权限
- 知识库创建、查询、修改、删除均以 JWT 中的 userId 为准。
- 文档查询、上传、删除增加知识库/用户归属校验。
- 不再信任 URL 或查询参数里的 userId。

## 3. RabbitMQ 文档消息
- `DocMsgDTO` 不再传 `DocumentReader` Lambda 和 `Path` 对象。
- 改为传 `documentId / kBaseId / fileType / filePath`，消息内容可以正常 JSON 序列化并被独立消费者处理。

## 4. 文档状态
- 解析阶段计算 `chunkCount`。
- Chunk 消费完成后按已落库 chunk 数判断是否 COMPLETED。
- 修复“第一个 chunk 完成就把整个文档标记 COMPLETED”的问题。

## 5. Chunk 幂等
- 消费前检查 `documentId + chunkIndex` 是否已经存在，减少 RabbitMQ 重投造成的重复 MySQL chunk。
- 注意：真正生产环境仍建议给数据库增加 `(document_id, chunk_index)` 唯一索引，并进一步处理 Qdrant 与 MySQL 的最终一致性。

## 6. 文件安全
- 服务器保存文件改用 UUID 文件名，不直接使用用户原始文件名。
- 文件类型改为从文件扩展名解析，并对路径进行 normalize 校验。

## 7. 密码
- 注册密码改为 BCrypt 哈希。
- 登录改为 `BCryptPasswordEncoder.matches()`。
- 运行项目需要提供环境变量 `MYSQL_PASSWORD` 和 `JWT_SECRET`。

## 8. 其他
- `Result.date` 改为 `Result.data`。
- 修复 MyBatis entity package 配置。
- 修复 `MethodArgumentTypeMismatchException` 的错误 import，并将请求参数错误返回 400。

## 注意

原数据库里如果已经保存的是明文密码，那么这些旧账号不能直接用 BCrypt 登录。开发阶段可以清空测试用户重新注册；如果要保留旧用户，需要做一次密码迁移。

另外，原配置中的数据库密码/JWT secret 不再写入新版 `application.yaml`。如果这些凭据曾经提交到 Git 远程仓库，应视为已经泄露并更换。
