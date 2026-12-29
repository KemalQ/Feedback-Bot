package com.feedbackbot.service.impl;

import com.feedbackbot.dao.AppUserDAO;
import com.feedbackbot.dao.FeedbackMessageDAO;
import com.feedbackbot.dao.InviteTokenDAO;
import com.feedbackbot.dao.RawDataDAO;
import com.feedbackbot.entity.AppUser;
import com.feedbackbot.enums.UserRole;
import com.feedbackbot.enums.UserState;
import com.feedbackbot.integrations.ai.SpringAIAnalysisService;
import com.feedbackbot.service.ProducerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MainServiceImplInviteRegistrationTest {

    private final RawDataDAO rawDataDAO = mock(RawDataDAO.class);
    private final InviteTokenDAO inviteTokenDAO = mock(InviteTokenDAO.class);
    private final ProducerService producerService = mock(ProducerService.class);
    private final AppUserDAO appUserDAO = mock(AppUserDAO.class);
    private final SpringAIAnalysisService springAIAnalysisService = mock(SpringAIAnalysisService.class);
    private final FeedbackMessageDAO feedbackMessageDAO = mock(FeedbackMessageDAO.class);
    private final FeedbackProcessingServiceImpl feedbackProcessingService = mock(FeedbackProcessingServiceImpl.class);
    private final KeyboardFactory keyboardFactory = mock(KeyboardFactory.class);

    private MainServiceImpl mainService;

    @BeforeEach
    void setUp() {
        mainService = new MainServiceImpl(rawDataDAO, inviteTokenDAO, producerService, appUserDAO,
                springAIAnalysisService, feedbackMessageDAO, feedbackProcessingService, keyboardFactory);
    }

    @Test
    void incrementsSharedInviteOnlyAfterSuccessfulRoleSelection() {
        AppUser appUser = choosingRoleUser();
        when(appUserDAO.findByTelegramUserIdForUpdate(42L)).thenReturn(Optional.of(appUser));
        when(inviteTokenDAO.recordSuccessfulRegistration(anyLong(), any())).thenReturn(1);
        when(keyboardFactory.formatRole(UserRole.MECHANIC)).thenReturn("Mechanic");

        mainService.processCallback(callbackUpdate(), "ROLE_MECHANIC");

        assertEquals(UserState.ACTIVE, appUser.getState());
        assertEquals(UserRole.MECHANIC, appUser.getRole());
        assertNull(appUser.getPendingInviteTokenId());
        verify(inviteTokenDAO).recordSuccessfulRegistration(anyLong(), any());
    }

    @Test
    void doesNotCompleteOrCountRegistrationIfInviteExpiredOrRevokedBeforeRoleSelection() {
        AppUser appUser = choosingRoleUser();
        when(appUserDAO.findByTelegramUserIdForUpdate(42L)).thenReturn(Optional.of(appUser));
        when(inviteTokenDAO.recordSuccessfulRegistration(anyLong(), any())).thenReturn(0);

        mainService.processCallback(callbackUpdate(), "ROLE_MECHANIC");

        assertEquals(UserState.NEW, appUser.getState());
        assertNull(appUser.getPendingInviteTokenId());
        verify(appUserDAO).save(appUser);
    }

    @Test
    void sharedInviteCountsSuccessfulRegistrationsFromDifferentEmployees() {
        AppUser firstEmployee = choosingRoleUser();
        AppUser secondEmployee = choosingRoleUser();
        secondEmployee.setId(8L);
        secondEmployee.setTelegramUserId(43L);
        when(appUserDAO.findByTelegramUserIdForUpdate(42L)).thenReturn(Optional.of(firstEmployee));
        when(appUserDAO.findByTelegramUserIdForUpdate(43L)).thenReturn(Optional.of(secondEmployee));
        when(inviteTokenDAO.recordSuccessfulRegistration(anyLong(), any())).thenReturn(1, 1);
        when(keyboardFactory.formatRole(UserRole.MECHANIC)).thenReturn("Mechanic");

        mainService.processCallback(callbackUpdate(42L), "ROLE_MECHANIC");
        mainService.processCallback(callbackUpdate(43L), "ROLE_MECHANIC");

        assertEquals(UserState.ACTIVE, firstEmployee.getState());
        assertEquals(UserState.ACTIVE, secondEmployee.getState());
        verify(inviteTokenDAO, times(2)).recordSuccessfulRegistration(anyLong(), any());
    }

    @Test
    void duplicateCallbackForAlreadyRegisteredUserDoesNotIncrementInviteCount() {
        AppUser appUser = choosingRoleUser();
        appUser.setState(UserState.ACTIVE);
        appUser.setPendingInviteTokenId(null);
        when(appUserDAO.findByTelegramUserIdForUpdate(42L)).thenReturn(Optional.of(appUser));

        mainService.processCallback(callbackUpdate(), "ROLE_MECHANIC");

        verify(inviteTokenDAO, never()).recordSuccessfulRegistration(anyLong(), any());
    }

    private AppUser choosingRoleUser() {
        return AppUser.builder()
                .id(7L)
                .telegramUserId(42L)
                .branch("North Branch")
                .state(UserState.CHOOSING_ROLE)
                .pendingInviteTokenId(11L)
                .build();
    }

    private Update callbackUpdate() {
        return callbackUpdate(42L);
    }

    private Update callbackUpdate(Long telegramUserId) {
        User telegramUser = mock(User.class);
        when(telegramUser.getId()).thenReturn(telegramUserId);
        Update update = mock(Update.class, RETURNS_DEEP_STUBS);
        when(update.getCallbackQuery().getMessage().getChatId()).thenReturn(telegramUserId);
        when(update.getCallbackQuery().getFrom()).thenReturn(telegramUser);
        return update;
    }
}
