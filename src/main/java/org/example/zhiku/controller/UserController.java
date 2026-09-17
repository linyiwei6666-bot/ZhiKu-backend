package org.example.zhiku.controller;

import org.example.zhiku.DTO.LoginDTO;
import org.example.zhiku.DTO.RegisterDTO;
import org.example.zhiku.VO.LoginVO;
import org.example.zhiku.common.result.Result;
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

    @PostMapping("/Login")
    public ResponseEntity<Result<LoginVO>> Login(@RequestBody LoginDTO loginDTO){
        return ResponseEntity.ok(Result.success(userService.LoginService(loginDTO)));
    }

    @PostMapping("/Register")
    public ResponseEntity<Result<Boolean>> Register(@RequestBody RegisterDTO registerDTO){
        return ResponseEntity.ok(Result.success(userService.RegisterService(registerDTO)));
    }
}
