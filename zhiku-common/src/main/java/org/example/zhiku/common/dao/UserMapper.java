package org.example.zhiku.common.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.example.zhiku.common.entity.User;
import java.util.List;

@Mapper
public interface UserMapper extends BaseMapper<User> {
    @Select("select * from user where username = #{username} limit 1")
    User selectByName(String username);

    @Select("select * from user where username = #{username} or email = #{email}")
    List<User> selectByNameOrEmail(String username, String email);
}
