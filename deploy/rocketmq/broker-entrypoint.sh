#!/bin/sh
# RocketMQ Broker 启动前修复 store/logs 目录权限（Docker 命名卷默认 root 所有）
set -e

mkdir -p /home/rocketmq/store /home/rocketmq/logs
chown -R rocketmq:rocketmq /home/rocketmq/store /home/rocketmq/logs

export PATH="/opt/java/openjdk/bin:${PATH}"
cd /home/rocketmq/rocketmq-5.3.0/bin

exec runuser -u rocketmq -- sh mqbroker -c /etc/rocketmq/broker.conf
