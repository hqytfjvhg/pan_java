package com.imooc.pan.schedule.test;

import com.imooc.pan.schedule.ScheduleManager;
import com.imooc.pan.schedule.test.config.ScheduleTestConfig;
import com.imooc.pan.schedule.test.task.SimpleScheduleTask;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

/**
 * 定时任务模块单元测试
 */
@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration(classes = ScheduleTestConfig.class)
public class ScheduleTaskTest {

    @Autowired
    private ScheduleManager manager;

    @Autowired
    private SimpleScheduleTask scheduleTask;

    @Test
    public void testRunScheduleTask() throws Exception {

        //从0秒开始 每5秒执行一次  后面记得给一个空格
        String cron = "0/5 * * * * ? ";

        String key = manager.startTask(scheduleTask, cron);

        Thread.sleep(10000);

        //更新cron表达式
        cron = "0/1 * * * * ? ";
        key = manager.changeTask(key, cron);


        Thread.sleep(10000);
        manager.stopTask(key);

    }

}
