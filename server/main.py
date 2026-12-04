import asyncio
import json
import os
from pathlib import Path
from typing import Any, Dict, List, Optional

from fastapi import FastAPI, Header, HTTPException
from fastapi.responses import StreamingResponse
from gemini_webapi import GeminiClient
from pydantic import BaseModel

app = FastAPI(title="OreoGem Cookie Proxy", version="1.0.0")

COOKIE_FILE = Path(os.getenv("OREOGEM_COOKIE_FILE", "/tmp/oreogem_cookies.json"))
PROXY_TOKEN = os.getenv("PROXY_TOKEN", "").strip()

DEFAULT_MODELS = [
    "gemini-2.5-flash",
    "gemini-2.5-pro",
    "gemini-3.0-flash",
    "unspecified",
]

client_lock = asyncio.Lock()
gemini_client: Optional[GeminiClient] = None
chat_sessions: Dict[str, Any] = {}


class HistoryItem(BaseModel):
    role: str
    content: str


class ChatRequest(BaseModel):
    chat_id: str
    model: str = "gemini-2.5-flash"
    message: str
    history: List[HistoryItem] = []


class CookieUpdateRequest(BaseModel):
    psid: str
    psidts: str = ""


def verify_token(x_proxy_token: Optional[str]) -> None:
    if PROXY_TOKEN and (x_proxy_token or "").strip() != PROXY_TOKEN:
        raise HTTPException(status_code=401, detail="Invalid X-Proxy-Token")


def load_saved_cookies() -> tuple[str, str]:
    if COOKIE_FILE.exists():
        try:
            data = json.loads(COOKIE_FILE.read_text(encoding="utf-8"))
            psid = str(data.get("psid", "")).strip()
            psidts = str(data.get("psidts", "")).strip()
            if psid:
                return psid, psidts
        except Exception:
            pass
    return (
        os.getenv("GEMINI_PSID", "").strip(),
        os.getenv("GEMINI_PSIDTS", "").strip(),
    )


async def init_client(psid: str, psidts: str) -> GeminiClient:
    global gemini_client
    async with client_lock:
        if gemini_client is not None:
            try:
                await gemini_client.close()
            except Exception:
                pass
            gemini_client = None
        chat_sessions.clear()

        if not psid:
            raise ValueError("Missing __Secure-1PSID cookie")

        new_client = GeminiClient(psid, psidts or None)
        await new_client.init(timeout=30, auto_close=False, close_delay=300, auto_refresh=True)
        gemini_client = new_client
        return new_client


@app.on_event("startup")
async def on_startup() -> None:
    psid, psidts = load_saved_cookies()
    if psid:
        try:
            await init_client(psid, psidts)
        except Exception as exc:
            print(f"[OreoGem] Startup cookie init failed: {exc}")


@app.get("/health")
async def health(x_proxy_token: Optional[str] = Header(default=None)):
    verify_token(x_proxy_token)
    psid, _ = load_saved_cookies()
    ready = gemini_client is not None
    if ready:
        msg = "Connected & Gemini session ready"
    elif psid:
        msg = "Server online, cookies need refresh"
    else:
        msg = "Server online — paste cookies below to activate"
    return {
        "status": "ok",
        "ready": ready,
        "cookie_configured": bool(psid),
        "message": msg,
    }


@app.get("/v1/models")
async def list_models(x_proxy_token: Optional[str] = Header(default=None)):
    verify_token(x_proxy_token)
    return {"models": DEFAULT_MODELS}


@app.post("/v1/cookies")
async def update_cookies(
    req: CookieUpdateRequest,
    x_proxy_token: Optional[str] = Header(default=None),
):
    verify_token(x_proxy_token)
    psid = req.psid.strip()
    psidts = req.psidts.strip()
    if not psid:
        raise HTTPException(status_code=400, detail="__Secure-1PSID is required")
    try:
        COOKIE_FILE.write_text(
            json.dumps({"psid": psid, "psidts": psidts}),
            encoding="utf-8",
        )
        await init_client(psid, psidts)
        return {"status": "ok", "message": "Cookies saved and Gemini session initialized."}
    except Exception as exc:
        raise HTTPException(status_code=400, detail=f"Cookie init failed: {exc}")


@app.post("/v1/chat/stream")
async def chat_stream(
    req: ChatRequest,
    x_proxy_token: Optional[str] = Header(default=None),
):
    verify_token(x_proxy_token)
    global gemini_client

    if gemini_client is None:
        psid, psidts = load_saved_cookies()
        if not psid:
            raise HTTPException(
                status_code=400,
                detail="Gemini cookies are not configured yet. Open Server Settings in OreoGem and paste __Secure-1PSID.",
            )
        try:
            await init_client(psid, psidts)
        except Exception as exc:
            raise HTTPException(
                status_code=401,
                detail=f"Gemini cookies expired or invalid ({exc}). Refresh them in Server Settings.",
            )

    async def event_generator():
        try:
            chat = chat_sessions.get(req.chat_id)
            prompt_to_send = req.message
            if chat is None:
                model_arg = None if req.model == "unspecified" else req.model
                chat = (
                    gemini_client.start_chat(model=model_arg)
                    if model_arg
                    else gemini_client.start_chat()
                )
                chat_sessions[req.chat_id] = chat
                if req.history:
                    recent = "\n".join(
                        f"{h.role.capitalize()}: {h.content}" for h in req.history[-6:]
                    )
                    prompt_to_send = (
                        f"Previous conversation context:\n{recent}\n\n"
                        f"Continue naturally and reply to the latest message:\n{req.message}"
                    )

            response = await chat.send_message(prompt_to_send)

            thoughts = getattr(response, "thoughts", None)
            if thoughts:
                yield f"data: {json.dumps({'type': 'thought', 'text': str(thoughts)})}\n\n"

            text = getattr(response, "text", "") or ""
            # Stream in smooth chunks so the native UI animates cleanly on Oreo
            chunk_size = 24
            for i in range(0, len(text), chunk_size):
                piece = text[i : i + chunk_size]
                yield f"data: {json.dumps({'type': 'delta', 'text': piece})}\n\n"
                await asyncio.sleep(0.012)

            yield f"data: {json.dumps({'type': 'done'})}\n\n"
        except Exception as exc:
            yield f"data: {json.dumps({'type': 'error', 'message': str(exc)})}\n\n"

    return StreamingResponse(event_generator(), media_type="text/event-stream")


if __name__ == "__main__":
    import uvicorn

    port = int(os.getenv("PORT", "8000"))
    uvicorn.run("main:app", host="0.0.0.0", port=port)
