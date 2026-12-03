package com.travel.platform.task;

import com.travel.platform.service.VoteService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 投票结算定时任务（P3 模块 D · T3.11）。
 * 每分钟扫描已截止但仍在 voting 的投票，自动结算揭晓票数。
 * 结算本身由 {@link VoteService#settleExpired()} 完成，与详情/确认的懒触发共用同一逻辑。
 */
@Component
public class VoteSettleTask {

    private static final Logger log = LoggerFactory.getLogger(VoteSettleTask.class);

    private final VoteService voteService;

    public VoteSettleTask(VoteService voteService) {
        this.voteService = voteService;
    }

    @Scheduled(fixedDelay = 60000, initialDelay = 60000)
    public void settleExpiredVotes() {
        try {
            int n = voteService.settleExpired();
            if (n > 0) {
                log.info("已结算 {} 条到期投票", n);
            }
        } catch (Exception e) {
            log.warn("投票结算失败：{}", e.getMessage());
        }
    }
}
