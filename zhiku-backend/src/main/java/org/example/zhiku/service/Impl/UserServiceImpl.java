package org.example.zhiku.service.Impl;

import org.example.zhiku.DTO.LoginDTO;
import org.example.zhiku.DTO.RegisterDTO;
import org.example.zhiku.VO.LoginVO;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.exception.BusinessException;
import org.example.zhiku.common.dao.UserMapper;
import org.example.zhiku.common.entity.User;
import org.example.zhiku.service.UserService;
import org.example.zhiku.utils.JwtUtil;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class UserServiceImpl implements UserService {
    @Autowired private UserMapper userMapper;
    @Autowired private JwtUtil jwtUtil;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Override
    public LoginVO LoginService(LoginDTO loginDTO) {
        User user = userMapper.selectByName(loginDTO.getUsername());
        if (user == null || !passwordEncoder.matches(loginDTO.getPassword(), user.getPassword())) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        String token = jwtUtil.createToken(user.getId(), user.getUsername());
        LoginVO vo = new LoginVO();
        BeanUtils.copyProperties(user, vo);
        vo.setToken(token);
        return vo;
    }

    @Override
    public Boolean RegisterService(RegisterDTO registerDTO) {
        if (registerDTO.getPassword() == null || !registerDTO.getPassword().equals(registerDTO.getPd_again())) {
            throw new BusinessException(ErrorCode.REGISTER_AGAIN_ERROR);
        }
        List<User> list = userMapper.selectByNameOrEmail(registerDTO.getUsername(), registerDTO.getEmail());
        if (list != null) {
            for (User i : list) {
                if (i.getUsername().equals(registerDTO.getUsername())) throw new BusinessException(ErrorCode.USER_ALREADY_EXISTS);
                if (i.getEmail().equals(registerDTO.getEmail())) throw new BusinessException(ErrorCode.Email_ALREADY_REGISTER);
            }
        }

        // 原错误代码：.password(registerDTO.getPassword())
        // 为什么改：明文密码进入数据库后，一旦数据库泄露，用户密码会直接暴露。
        // 改完后：MySQL 保存 BCrypt 哈希，登录通过 passwordEncoder.matches() 校验。
        User user = User.builder()
                .username(registerDTO.getUsername())
                .password(passwordEncoder.encode(registerDTO.getPassword()))
                .email(registerDTO.getEmail())
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build();
        userMapper.insert(user);
        return true;
    }

    @Override
    public Boolean LogoutService(Long userId) {
        jwtUtil.deleteToken(userId);
        return true;
    }
}

