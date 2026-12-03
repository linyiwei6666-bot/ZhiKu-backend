package org.example.zhiku.service;

import org.example.zhiku.DTO.LoginDTO;
import org.example.zhiku.DTO.RegisterDTO;
import org.example.zhiku.VO.LoginVO;

public interface UserService {
    LoginVO LoginService(LoginDTO loginDTO);
    Boolean RegisterService(RegisterDTO registerDTO);
    Boolean LogoutService(Long userId);
}
