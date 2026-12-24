FROM python:3.12-slim
ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1 PORT=8765 TUBEMIND_AI_PROVIDER=disabled
WORKDIR /app
RUN pip install --no-cache-dir 'psycopg[binary]>=3.2,<4'
COPY tubemind ./tubemind
COPY cloud ./cloud
COPY vendor ./vendor
RUN useradd --create-home --uid 10001 appuser && mkdir -p /tmp/tubemind && chown -R appuser:appuser /app /tmp/tubemind
USER appuser
EXPOSE 8765
CMD ["python","-m","tubemind.orchestration.cloud"]
