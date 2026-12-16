from contextlib import asynccontextmanager
import os
from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from src.api.routes import router as api_router
from src.pipeline import rag_service
from src.moderation.bootstrap import close_moderation, initialize_moderation
from src.moderation.router import router as moderation_router

@asynccontextmanager
async def lifespan(app: FastAPI):
    rag_service.initialize()
    try:
        await initialize_moderation(app)
        try:
            yield
        finally:
            await close_moderation(app)
    finally:
        rag_service.close()

app = FastAPI(
    title="Real Estate RAG API",
    version="1.0.0",
    lifespan=lifespan
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=[
        origin.strip() for origin in os.getenv(
            "CHAT_CORS_ORIGINS", "http://localhost:5173,http://127.0.0.1:5173"
        ).split(",") if origin.strip()
    ],
    allow_methods=["*"],
    allow_headers=["*"],
)

app.include_router(api_router)
app.include_router(moderation_router)


@app.get("/healthz")
def health():
    return {"status": "ok"}


if __name__ == "__main__":
    import uvicorn
    uvicorn.run("main:app", host="0.0.0.0", port=8000, reload=True)







