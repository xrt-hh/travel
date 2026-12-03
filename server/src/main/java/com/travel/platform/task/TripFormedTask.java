package com.travel.platform.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.travel.platform.entity.Recruit;
import com.travel.platform.mapper.RecruitMapper;
import com.travel.platform.service.TripService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 成团流转定时任务。
 * 每分钟扫描 status=waiting 且已过招募截止时间的招募，逐个转 formed 并生成行程。
 * 单条失败只记日志，不影响其余招募。
 */
@Component
public class TripFormedTask {

    private static final Logger log = LoggerFactory.getLogger(TripFormedTask.class);

    private final RecruitMapper recruitMapper;
    private final TripService tripService;

    public TripFormedTask(RecruitMapper recruitMapper, TripService tripService) {
        this.recruitMapper = recruitMapper;
        this.tripService = tripService;
    }

    @Scheduled(fixedDelay = 60000, initialDelay = 60000)
    public void formExpiredTrips() {
        List<Recruit> waiting = recruitMapper.selectList(new LambdaQueryWrapper<Recruit>()
                .eq(Recruit::getStatus, "waiting")
                .le(Recruit::getRecruitDeadline, LocalDateTime.now()));
        for (Recruit r : waiting) {
            try {
                tripService.formTrip(r.getId());
                log.info("招募 {} 已到截止时间，自动成团并生成行程", r.getId());
            } catch (Exception e) {
                log.warn("招募 {} 成团失败：{}", r.getId(), e.getMessage());
            }
        }
    }
}
