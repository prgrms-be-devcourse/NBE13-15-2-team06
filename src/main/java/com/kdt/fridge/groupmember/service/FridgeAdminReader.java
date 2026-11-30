package com.kdt.fridge.groupmember.service;

import com.kdt.fridge.groupmember.entity.FridgeMember;
import com.kdt.fridge.groupmember.entity.MemberRole;
import com.kdt.fridge.groupmember.repository.FridgeMemberRepository;
import com.kdt.fridge.notification.service.GroupAdminReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class FridgeAdminReader implements GroupAdminReader {
    private final FridgeMemberRepository fridgeMemberRepository;

    @Override
    public Map<Long, Set<Long>> findAdminIdsByGroupIds(Collection<Long> groupIds) {
        return fridgeMemberRepository.findAllByFridgeIdInAndRole(groupIds, MemberRole.ADMIN).stream()
                .collect(Collectors.groupingBy(member->member.getFridge().getId(),
                        Collectors.mapping(member -> member.getUser().getId(), Collectors.toSet())));
    }
}