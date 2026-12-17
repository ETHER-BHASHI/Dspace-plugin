FROM python:3.11-slim

WORKDIR /app
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY app.py .

ENV FAISS_MODEL=sentence-transformers/all-MiniLM-L6-v2
ENV FAISS_INDEX_TYPE=IndexFlatIP
ENV FAISS_DATA_DIR=/data/faiss

EXPOSE 8090
CMD ["uvicorn", "app:app", "--host", "0.0.0.0", "--port", "8090"]
