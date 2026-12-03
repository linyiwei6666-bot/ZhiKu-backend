package org.example.zhiku.service;

import org.example.zhiku.DTO.KBaseDTO;
import org.example.zhiku.VO.KBaseVO;

import java.util.List;

public interface KBaseService {
    Boolean CreateKBaseService(Long userId, KBaseDTO kBaseDTO);
    List<KBaseVO> UserKBaseService(Long userId);
    Boolean DelKBaseService(Long userId, Long id);
    Boolean CleanupDeletedKBase(Long kbaseId);
    Boolean UpdKBaseService(Long userId, Long id, KBaseDTO kBaseDTO);
}
