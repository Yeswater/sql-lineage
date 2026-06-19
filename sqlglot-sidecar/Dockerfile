# SQLGlot Sidecar Dockerfile
# 基于 Python 3.12 slim 镜像

#FROM python:3.12-slim
FROM swr.cn-north-4.myhuaweicloud.com/ddn-k8s/docker.io/python:3.12-slim

LABEL maintainer="wateryes"
LABEL description="SQLGlot Sidecar — 血缘分析微服务（基于 SQLGlot AST）"

# 设置工作目录
WORKDIR /app

# 安装依赖
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt && \
    pip install --no-cache-dir gunicorn

# 复制应用代码
COPY . .

# 暴露端口
EXPOSE 8081

# 健康检查
HEALTHCHECK --interval=10s --timeout=5s --start-period=5s --retries=3 \
    CMD python -c "import urllib.request; urllib.request.urlopen('http://localhost:8081/health')" || exit 1

# 启动（使用 gunicorn + uvicorn workers 提升并发性能）
CMD ["gunicorn", "main:app", "--worker-class", "uvicorn.workers.UvicornWorker", "--bind", "0.0.0.0:8081", "--workers", "4", "--timeout", "30", "--max-requests", "10000", "--max-requests-jitter", "1000"]
