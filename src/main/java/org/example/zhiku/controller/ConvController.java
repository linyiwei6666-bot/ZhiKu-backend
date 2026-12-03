package org.example.zhiku.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.example.zhiku.DTO.ConvDTO;
import org.example.zhiku.VO.ConvVO;
import org.example.zhiku.aop.Log;
import org.example.zhiku.common.result.Result;
import org.example.zhiku.interceptor.JwtInterceptor;
import org.example.zhiku.service.ConvService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class ConvController {
    @Autowired
    private ConvService convService;
    @Log("创建会话")
    @PostMapping("/creConv")
    public ResponseEntity<Result<Boolean>> creConv(@Valid @RequestBody ConvDTO convDTO, HttpServletRequest request){
        Long userId = (Long) request.getAttribute(JwtInterceptor.USER_ID_ATTRIBUTE);
        return ResponseEntity.ok(Result.success(convService.creConvService(userId, convDTO)));
    }
    @Log("删除会话")
    @DeleteMapping("/delConv/{convId}")
    public ResponseEntity<Result<Boolean>> delConv(@PathVariable Long convId, HttpServletRequest request){
        Long userId = (Long) request.getAttribute(JwtInterceptor.USER_ID_ATTRIBUTE);
        return ResponseEntity.ok(Result.success(convService.delConvService(userId, convId)));
    }
    @GetMapping("/ConvList")
    public ResponseEntity<Result<List<ConvVO>>> ConvList(HttpServletRequest request){
        Long userId = (Long) request.getAttribute(JwtInterceptor.USER_ID_ATTRIBUTE);
        return ResponseEntity.ok(Result.success(convService.selConvByUserIdService(userId)));
    }
}
