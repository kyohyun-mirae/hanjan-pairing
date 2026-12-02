package com.hanjan.common;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.hanjan.board.Comment;
import com.hanjan.board.CommentRepository;
import com.hanjan.board.Post;
import com.hanjan.board.PostRepository;
import com.hanjan.pairing.LikeRepository;
import com.hanjan.pairing.PairingLike;
import com.hanjan.user.AuthService;
import com.hanjan.user.User;
import com.hanjan.user.UserRepository;

/**
 * 시연용 초기 데이터 (테스트 계정, 게시글, 인기 조합 좋아요).
 * H2 파일 DB라 데이터가 남으므로 **테이블이 비어 있을 때만** 넣는다 (서버를 다시 켜도 중복으로 안 들어감)
 * 처음 상태로 되돌리려면: 서버를 끄고 backend/data 폴더를 지운 뒤 다시 실행
 */
@Component
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final AuthService authService;
    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final LikeRepository likeRepository;
    /** 시연용 계정 비밀번호. 개발은 password1, 배포(prod)는 ADMIN_PASSWORD 환경변수 (없으면 서버가 안 켜짐) */
    private final String seedPassword;

    public DataInitializer(AuthService authService, UserRepository userRepository, PostRepository postRepository,
                           CommentRepository commentRepository, LikeRepository likeRepository,
                           @Value("${app.seed.password:password1}") String seedPassword) {
        this.authService = authService;
        this.userRepository = userRepository;
        this.postRepository = postRepository;
        this.commentRepository = commentRepository;
        this.likeRepository = likeRepository;
        this.seedPassword = seedPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() == 0) {
            if (seedPassword == null || seedPassword.isBlank()) {
                // 공개 서버에 누구나 아는 비밀번호로 관리자 계정이 생기지 않도록
                throw new IllegalStateException("배포 서버는 ADMIN_PASSWORD 환경변수로 관리자(dongdong) 비밀번호를 정해야 해요.");
            }
            seedUsersAndPosts();
            log.info("시연용 계정과 게시글을 넣었어요. (dongdong{})", "password1".equals(seedPassword) ? " / password1" : "");
        }
        if (likeRepository.count() == 0) {
            seedLikes();
        }
    }

    private void seedUsersAndPosts() {
        // 테스트 계정 (비밀번호는 BCrypt로 저장됨)
        User dongdong = authService.createUser("dongdong", seedPassword, "동동");
        User spicy = authService.createUser("spicy", seedPassword, "매운맛중독");

        Post p1 = postRepository.save(new Post("레드와인 + 떡볶이 조합 후기",
                "달달한 와인이면 괜찮은데 드라이하면 별로였어요.", dongdong));
        p1.seedCounts(1, 2);
        Post p2 = postRepository.save(new Post("막걸리에 크림치즈 크래커 해보신 분?",
                "막걸리 산미랑 크림치즈가 생각보다 잘 맞아요.", dongdong));
        p2.seedCounts(2, 1);
        Post p3 = postRepository.save(new Post("편의점 하이볼 + 불닭볶음면 의외로 좋음",
                "매운 거 먹고 탄산 섞인 하이볼 마시면 입이 리셋돼요.\n레몬 하이볼 추천.", spicy));
        p3.seedCounts(5, 0);   // 추천 3개 이상 → 개념글
        commentRepository.save(new Comment(p3, dongdong, "인정합니다"));
    }

    /** 인기 조합 랭킹이 처음부터 비어 있지 않도록 시연용 좋아요를 넣음 (client_id가 seed-로 시작) */
    private void seedLikes() {
        // 이름은 drinks.json(types.name) / foods.json(foods.name)에 있는 것만
        Map<String, Integer> counts = Map.of(
                "소주|삼겹살구이", 12,
                "라거|닭튀김", 10,
                "막걸리|해물파전", 9,
                "화이트 와인|모듬회", 5,
                "위스키|견과", 4);
        List<PairingLike> likes = counts.entrySet().stream()
                .flatMap(e -> java.util.stream.IntStream.rangeClosed(1, e.getValue())
                        .mapToObj(i -> new PairingLike(e.getKey(), "seed-" + i)))
                .toList();
        likeRepository.saveAll(likes);
    }
}
