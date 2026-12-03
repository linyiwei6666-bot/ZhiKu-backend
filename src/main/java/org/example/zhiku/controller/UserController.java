package org.example.zhiku.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.example.zhiku.DTO.LoginDTO;
import org.example.zhiku.DTO.RegisterDTO;
import org.example.zhiku.VO.LoginVO;
import org.example.zhiku.aop.Log;
import org.example.zhiku.common.result.Result;
import org.example.zhiku.interceptor.JwtInterceptor;
import org.example.zhiku.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UserController {
    @Autowired
    private UserService userService;

    @Log("用户登录")
    @PostMapping("/Login")
    public ResponseEntity<Result<LoginVO>> Login(@Valid @RequestBody LoginDTO loginDTO){
        return ResponseEntity.ok(Result.success(userService.LoginService(loginDTO)));
    }

    @Log("用户注册")
    @PostMapping("/Register")
    public ResponseEntity<Result<Boolean>> Register(@Valid @RequestBody RegisterDTO registerDTO){
        return ResponseEntity.ok(Result.success(userService.RegisterService(registerDTO)));
    }

    @Log("用户登出")
    @PostMapping("/Logout")
    public ResponseEntity<Result<Boolean>> Logout(HttpServletRequest request){
        Long userId = (Long) request.getAttribute(JwtInterceptor.USER_ID_ATTRIBUTE);
        return ResponseEntity.ok(Result.success(userService.LogoutService(userId)));
    }
}
