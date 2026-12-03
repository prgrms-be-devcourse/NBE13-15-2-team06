package com.kdt.fridge.groupmember.service;

import com.kdt.fridge.groupmember.entity.MemberRole;
import com.kdt.fridge.groupmember.repository.FridgeMemberRepository;
import com.kdt.fridge.notification.service.GroupAdminReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// 냉장고별 관리자 이상(관리자 + 슈퍼관리자) ID 조회 (알림용)
@Component
@RequiredArgsConstructor
public class FridgeAdminReader implements GroupAdminReader {
    private final FridgeMemberRepository fridgeMemberRepository;

    @Override
    public Map<Long, Set<Long>> findAdminIdsByGroupIds(Collection<Long> groupIds) {
        return fridgeMemberRepository
                .findAllByFridgeIdInAndRoleIn(groupIds, List.of(MemberRole.ADMIN, MemberRole.SUPER_ADMIN)).stream()
                .collect(Collectors.groupingBy(member -> member.getFridge().getId(),
                        Collectors.mapping(member -> member.getUser().getId(), Collectors.toSet())));
    }
}