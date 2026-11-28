package com.foodcheck.foodcheck.member;

import java.time.Clock;
import java.time.LocalDate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberService {
    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public MemberService(MemberRepository memberRepository, PasswordEncoder passwordEncoder, Clock clock) {
        this.memberRepository = memberRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Transactional
    public Member signup(SignupForm form) {
        if (memberRepository.existsByUsername(form.getUsername())) {
            throw new DuplicateMemberException("username", "이미 사용 중인 아이디입니다.");
        }
        if (memberRepository.existsByEmail(form.getEmail())) {
            throw new DuplicateMemberException("email", "이미 가입된 이메일입니다.");
        }

        var member = new Member(form.getUsername(), form.getEmail(),
                passwordEncoder.encode(form.getPassword()));
        try {
            // 동시에 같은 아이디로 가입하면 DB의 unique 제약이 막는다
            return memberRepository.saveAndFlush(member);
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateMemberException("username", "이미 사용 중인 아이디 또는 이메일입니다.");
        }
    }

    @Transactional(readOnly = true)
    public Member get(String username) {
        return memberRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("회원을 찾을 수 없습니다: " + username));
    }

    @Transactional
    public void changeEmail(String username, String newEmail, String currentPassword) {
        var member = get(username);
        checkPassword(member, currentPassword);
        if (member.getEmail().equals(newEmail)) {
            return;
        }
        if (memberRepository.existsByEmail(newEmail)) {
            throw new DuplicateMemberException("email", "이미 가입된 이메일입니다.");
        }
        member.changeEmail(newEmail);
        memberRepository.save(member);
    }

    @Transactional
    public void changePassword(String username, String currentPassword, String newPassword) {
        var member = get(username);
        checkPassword(member, currentPassword);
        member.changePasswordHash(passwordEncoder.encode(newPassword));
        memberRepository.save(member);
    }

    @Transactional
    public void cancelPro(String username) {
        var member = get(username);
        member.cancelPro();
        memberRepository.save(member);
    }

    /** 분석기록은 AnalysisService가 먼저 지운 뒤 호출한다. */
    @Transactional
    public void delete(Member member) {
        memberRepository.delete(member);
    }

    public void checkPassword(Member member, String rawPassword) {
        if (rawPassword == null || !passwordEncoder.matches(rawPassword, member.getPasswordHash())) {
            throw new WrongPasswordException();
        }
    }
}
