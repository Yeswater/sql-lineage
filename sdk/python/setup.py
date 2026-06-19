# SQL 血缘分析平台 Python SDK
#
# 安装：
#   pip install sqllineage-sdk
#
# 或本地开发安装：
#   cd sdk/python
#   pip install -e .
#

from setuptools import setup, find_packages

setup(
    name="sqllineage-sdk",
    version="1.0.0",
    description="SQL 血缘分析平台 Python SDK — 提供 API 客户端，方便第三方系统集成血缘分析能力",
    long_description=open("README.md", encoding="utf-8").read(),
    long_description_content_type="text/markdown",
    author="wateryes",
    author_email="wateryes@example.com",
    url="https://github.com/wateryes/sql-lineage",
    packages=find_packages(),
    python_requires=">=3.10",
    classifiers=[
        "Development Status :: 4 - Beta",
        "Intended Audience :: Developers",
        "License :: OSI Approved :: Apache Software License",
        "Programming Language :: Python :: 3",
        "Programming Language :: Python :: 3.10",
        "Programming Language :: Python :: 3.11",
        "Programming Language :: Python :: 3.12",
    ],
)
