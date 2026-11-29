"""Schemas Pydantic : ils valident les donnees ET generent la documentation Swagger."""
from pydantic import BaseModel, Field


class HelloResponse(BaseModel):
    message: str = Field(..., examples=["hello I'm microservice notification"])