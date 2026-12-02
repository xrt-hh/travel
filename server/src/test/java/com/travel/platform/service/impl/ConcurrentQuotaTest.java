package com.travel.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.travel.platform.dto.ApplyDTO;
import com.travel.platform.entity.Application;
import com.travel.platform.entity.Recruit;
import com.travel.platform.mapper.ApplicationMapper;
import com.travel.platform.mapper.RecruitMapper;
import com.travel.platform.service.ApplicationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 并发名额控制测试（T2.8 核心）。
 * 名额=1 时 100 个申请并发审批 → 恰好 1 人正式成员、99 人候补、无超卖。
 * 直接调用 service 层（事务 + SELECT...FOR UPDATE + 唯一约束在真实事务下生效）。
 */
@SpringBootTest
class ConcurrentQuotaTest {

    private static final long OWNER_ID = 2L;
    private static final int APPLICANTS = 100;

    @Autowired
    private ApplicationService applicationService;

    @Autowired
    private ApplicationMapper applicationMapper;

    @Autowired
    private RecruitMapper recruitMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setup() {
        jdbcTemplate.update("DELETE FROM waitlist WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T2C%')");
        jdbcTemplate.update("DELETE FROM member WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T2C%')");
        jdbcTemplate.update("DELETE FROM application WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T2C%')");
        jdbcTemplate.update("DELETE FROM recruit WHERE title LIKE 'T2C%'");
    }

    private Long insertRecruit() {
        Recruit r = new Recruit();
        r.setOwnerId(OWNER_ID);
        r.setRecruitType("normal");
        r.setTitle("T2C并发测试-" + System.nanoTime());
        r.setDescription("并发名额控制");
        r.setCoverUrl("http://cover/c.jpg");
        r.setDestinationId(1L);
        r.setDestinationVisible(1);
        r.setDraftVisible(1);
        r.setBudgetMin(200);
        r.setBudgetMax(500);
        r.setDays(2);
        r.setStartDate(LocalDate.of(2026, 5, 1));
        r.setEndDate(LocalDate.of(2026, 5, 2));
        r.setRecruitDeadline(LocalDateTime.of(2026, 4, 25, 12, 0));
        r.setQuota(1);
        r.setBackupConfirmHours(24);
        r.setStatus("recruiting");
        r.setRevealed(0);
        r.setViewCount(0);
        recruitMapper.insert(r);
        return r.getId();
    }

    @Test
    void concurrentQuotaNoOversell() throws Exception {
        Long rid = insertRecruit();

        // 100 个用户报名
        List<Long> appIds = new ArrayList<>();
        for (int i = 0; i < APPLICANTS; i++) {
            long uid = 91000 + i;
            ApplyDTO dto = new ApplyDTO();
            dto.setReason("时间确定，想参加");
            applicationService.apply(uid, rid, dto);
            Application app = applicationMapper.selectOne(new LambdaQueryWrapper<Application>()
                    .eq(Application::getRecruitId, rid)
                    .eq(Application::getUserId, uid));
            appIds.add(app.getId());
        }
        assertEquals(APPLICANTS, appIds.size());

        // 100 个并发审批（团主同时审批）。线程池大小 >= 任务数，否则 ready 闩锁死锁。
        ExecutorService pool = Executors.newFixedThreadPool(APPLICANTS);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch ready = new CountDownLatch(APPLICANTS);
        List<Future<?>> futures = new ArrayList<>();
        for (long appId : appIds) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                applicationService.approve(OWNER_ID, appId);
                return null;
            }));
        }
        ready.await();
        start.countDown();
        for (Future<?> f : futures) {
            f.get(60, TimeUnit.SECONDS);
        }
        pool.shutdown();

        // 断言：恰好 1 正式成员、99 候补，无超卖
        long formal = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM member WHERE recruit_id = ? AND member_role <> 'backup' AND left_at IS NULL",
                Long.class, rid);
        long backup = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM member WHERE recruit_id = ? AND member_role = 'backup' AND left_at IS NULL",
                Long.class, rid);
        assertEquals(1, formal, "正式成员应恰好 1 人（无超卖）");
        assertEquals(APPLICANTS - 1, backup, "候补应恰好 99 人");
    }
}
