FROM python:3.12-slim-bookworm
WORKDIR /app
ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1
COPY requirements.lock ./
RUN pip install --no-cache-dir -r requirements.lock
COPY pyproject.toml README.md ./
COPY src/creatorbridge ./src/creatorbridge
RUN pip install --no-cache-dir --no-deps . \
    && useradd --uid 10001 --create-home creatorbridge \
    && mkdir /data && chown creatorbridge:creatorbridge /data
USER creatorbridge
ENV CREATORBRIDGE_HOST=0.0.0.0 CREATORBRIDGE_PORT=8080 CREATORBRIDGE_DATABASE=/data/fuxiaoyi.sqlite3
EXPOSE 8080
CMD ["creatorbridge", "http"]
