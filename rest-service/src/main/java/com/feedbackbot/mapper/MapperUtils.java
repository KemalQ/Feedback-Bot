package com.feedbackbot.mapper;

import com.feedbackbot.feedback.dto.FeedbackResponseDto;
import com.feedbackbot.token.dto.InviteTokenResponseDto;
import com.feedbackbot.entity.FeedbackMessage;
import com.feedbackbot.entity.InviteToken;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface MapperUtils {
    @Mapping(source = "user.branch", target = "branch")
    @Mapping(source = "user.role", target = "role") // taking only branch and role from user
    FeedbackResponseDto toFeedbackResponseDto(FeedbackMessage feedback);

    @Mapping(target = "isActive", expression = "java(savedToken.isAvailableAt(java.time.LocalDateTime.now()))")
    @Mapping(target = "expired", expression = "java(savedToken.isExpiredAt(java.time.LocalDateTime.now()))")
    InviteTokenResponseDto toInviteTokenResponseDto(InviteToken savedToken);
}
