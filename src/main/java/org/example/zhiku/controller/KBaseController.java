package org.example.zhiku.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.example.zhiku.DTO.KBaseDTO;
import org.example.zhiku.VO.KBaseVO;
import org.example.zhiku.aop.Log;
import org.example.zhiku.common.result.Result;
import org.example.zhiku.interceptor.JwtInterceptor;
import org.example.zhiku.service.KBaseService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class KBaseController {
    @Autowired
    private KBaseService kBaseService;

    @Log("创建知识库")
    @PostMapping("/CreateKBase")
    public ResponseEntity<Result<Boolean>> CreateKBase(@Valid @RequestBody KBaseDTO kBaseDTO, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(JwtInterceptor.USER_ID_ATTRIBUTE);
        return ResponseEntity.ok(Result.success(kBaseService.CreateKBaseService(userId, kBaseDTO)));
    }

    @GetMapping("/UserKBaseList")
    public ResponseEntity<Result<List<KBaseVO>>> UserKBaseList(HttpServletRequest request) {
        // 原错误代码：UserKBaseList(Long userId)
        // 为什么改：userId 不应该由前端决定，否则用户可以传入其他人的 userId 读取数据。
        // 改完后：userId 从已经验证过的 JWT 中取得，只能查询当前用户自己的知识库。
        Long userId = (Long) request.getAttribute(JwtInterceptor.USER_ID_ATTRIBUTE);
        return ResponseEntity.ok(Result.success(kBaseService.UserKBaseService(userId)));
    }

    @Log("删除知识库")
    @DeleteMapping("/DelKBase/{id}")
    public ResponseEntity<Result<Boolean>> DelKBase(@PathVariable Long id, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(JwtInterceptor.USER_ID_ATTRIBUTE);
        return ResponseEntity.ok(Result.success(kBaseService.DelKBaseService(userId, id)));
    }

    @Log("修改知识库")
    @PutMapping("/UpdKBase/{id}")
    public ResponseEntity<Result<Boolean>> UpdKBase(@PathVariable Long id, @Valid @RequestBody KBaseDTO kBaseDTO, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(JwtInterceptor.USER_ID_ATTRIBUTE);
        return ResponseEntity.ok(Result.success(kBaseService.UpdKBaseService(userId, id, kBaseDTO)));
    }
}
