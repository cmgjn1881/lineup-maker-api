package com.lineupmaker.formation.repository;

import com.lineupmaker.formation.entity.FormationPlayer;

import java.util.List;

/** 선수 배치를 한꺼번에 저장한다. FormationPlayerRepository에 붙여 쓴다. */
public interface FormationPlayerBatchRepository {

    /**
     * 배치를 JDBC 배치 INSERT로 저장한다. 운영에서는 reWriteBatchedInserts로 INSERT 한 문장이 된다.
     * saveAll을 쓰면 ID가 IDENTITY라 Hibernate가 배치를 끄고 한 줄씩 보내, 서버(싱가포르)와 DB(서울) 사이를
     * 배치 수만큼(4쿼터 × 11명이면 44번) 오가 수정에 수 초가 걸렸다.
     * 저장한 행은 영속성 컨텍스트에 올라가지 않으므로, 같은 트랜잭션에서는 엔티티 대신 쿼리로 읽는다.
     */
    void insertAll(List<FormationPlayer> placements);
}
