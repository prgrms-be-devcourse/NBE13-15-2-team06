package com.kdt.fridge.notification.service;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

public interface GroupAdminReader {
    // groupId -> 관리자 userId 목록
    Map<Long, Set<Long>> findAdminIdsByGroupIds(Collection<Long> groupIds);
}