package com.dkd.manage.mapper;

import com.dkd.manage.domain.AiRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface AiRecordMapper {

    @Insert("insert into tb_ai_record " +
            "(record_id, ai_type, biz_key, model_name, prompt_context, ai_response, " +
            " is_valid, is_adopted, cost_ms, token_input, token_output, error_msg, create_time) " +
            "values (#{recordId}, #{aiType}, #{bizKey}, #{modelName}, #{promptContext}, #{aiResponse}, " +
            " #{isValid}, #{isAdopted}, #{costMs}, #{tokenInput}, #{tokenOutput}, #{errorMsg}, now())")
    int insert(AiRecord record);

    @Update("update tb_ai_record set is_adopted = 1 where record_id = #{recordId}")
    int markAdopted(@Param("recordId") String recordId);
}