package com.lineupmaker.user.service;

import com.lineupmaker.user.entity.UserIdentity;
import com.lineupmaker.user.entity.Users;
import com.lineupmaker.user.repository.UserIdentityRepository;
import com.lineupmaker.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

/**
 * 로그인 수단(user_identity) 조회.
 *
 * <p>user_identity 마이그레이션을 실행한 뒤 이전 코드로 가입한 사용자는 이 테이블에 행이 없고
 * users.provider / provider_id에만 로그인 수단이 있다. 그런 사용자는 처음 조회할 때 행을 만들어 채운다.
 * users.provider / provider_id를 정리할 때 이 보정도 함께 지운다.
 */
@Service
@RequiredArgsConstructor
public class SocialIdentityService {

    private final UserIdentityRepository identityRepository;
    private final UserRepository userRepository;

    /** 로그인 수단으로 계정을 찾는다. 쓰기 트랜잭션 안에서 부른다. */
    public Optional<UserIdentity> find(String provider, String providerId) {
        Optional<UserIdentity> found = identityRepository.findWithUser(provider, providerId);
        if (found.isPresent()) {
            return found;
        }
        return userRepository.findByProviderAndProviderId(provider, providerId)
                .map(user -> identityRepository.save(legacyIdentity(user)));
    }

    /** 계정에 연결된 로그인 수단(연결한 순서). 쓰기 트랜잭션 안에서 부른다. */
    public List<UserIdentity> load(Users user) {
        List<UserIdentity> identities = identityRepository.findByUser_UserIdOrderByLinkedAtAscIdentityIdAsc(user.getUserId());
        if (identities.isEmpty() && user.getProviderId() != null) {
            return find(user.getProvider(), user.getProviderId()).stream().toList();
        }
        return identities;
    }

    /** 조회 전용(readOnly 트랜잭션): 행이 없으면 저장하지 않고 users의 값으로 보여 준다. */
    public List<UserIdentity> describe(Users user) {
        List<UserIdentity> identities = identityRepository.findByUser_UserIdOrderByLinkedAtAscIdentityIdAsc(user.getUserId());
        if (identities.isEmpty() && user.getProviderId() != null) {
            return List.of(legacyIdentity(user));
        }
        return identities;
    }

    private static UserIdentity legacyIdentity(Users user) {
        return new UserIdentity(user, user.getProvider(), user.getProviderId(), user.getEmail(),
                user.getCreatedAt().toInstant(ZoneOffset.UTC));
    }
}
