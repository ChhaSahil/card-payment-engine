FROM python:3.10-slim

WORKDIR /app

# Install dependencies first for better Docker layer caching
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY . .

EXPOSE 8082

# Default command runs the FastAPI server; overridden for the consumer in docker-compose
CMD ["uvicorn", "api:app", "--host", "0.0.0.0", "--port", "8082"]
