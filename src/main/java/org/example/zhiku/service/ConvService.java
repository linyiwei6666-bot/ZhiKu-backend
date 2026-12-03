package org.example.zhiku.service;

import org.example.zhiku.DTO.ConvDTO;
import org.example.zhiku.VO.ConvVO;

import java.util.List;

public interface ConvService {
    Boolean creConvService(Long userId, ConvDTO convDTO);
    Boolean delConvService(Long userId, Long convId);
    Boolean cleanUpConvService(Long convId);
    List<ConvVO> selConvByUserIdService(Long userId);
}
