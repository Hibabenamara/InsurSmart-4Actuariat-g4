"""Consommateur RabbitMQ de notification-service (bibliotheque aio-pika).

Chemin d'un message : producteur -> exchange topic insursmart.events -> binding -> file -> ce consommateur.
RABBITMQ_ENABLED=false pour le desactiver (tests). RABBITMQ_URL pour changer l'adresse (Docker).
"""
import json
import os

import aio_pika

from app.messaging.handlers import handle_event

EXCHANGE = "insursmart.events"

# file -> routing keys ecoutees. Memes noms que RabbitConfig de contract-service.
QUEUES: dict[str, list[str]] = {
    "notification.contract-events": ["subscription.*", "contract.*"],
}


def rabbit_enabled() -> bool:
    return os.getenv("RABBITMQ_ENABLED", "true").lower() != "false"


def rabbit_url() -> str:
    return os.getenv("RABBITMQ_URL", "amqp://guest:guest@localhost:5672/")


class EventConsumer:
    def __init__(self) -> None:
        self.connection: aio_pika.abc.AbstractRobustConnection | None = None

    async def start(self) -> None:
        # connect_robust : se reconnecte tout seul si RabbitMQ redemarre
        self.connection = await aio_pika.connect_robust(rabbit_url())
        channel = await self.connection.channel()
        await channel.set_qos(prefetch_count=10)

        exchange = await channel.declare_exchange(EXCHANGE, aio_pika.ExchangeType.TOPIC, durable=True)
        for queue_name, routing_keys in QUEUES.items():
            queue = await channel.declare_queue(queue_name, durable=True)
            for key in routing_keys:
                await queue.bind(exchange, routing_key=key)
            await queue.consume(self.on_message)
            print(f"RabbitMQ : ecoute de la file {queue_name} ({', '.join(routing_keys)})")

    async def on_message(self, message: aio_pika.abc.AbstractIncomingMessage) -> None:
        # process() envoie l'ACK a la fin du bloc : le message est alors retire de la file
        async with message.process():
            try:
                event = json.loads(message.body)
            except json.JSONDecodeError:
                print(f"Message illisible ignore : {message.body[:100]!r}")
                return
            print(f"Recu {message.routing_key} (eventId={event.get('eventId')})")
            handle_event(event)

    async def stop(self) -> None:
        if self.connection is not None:
            await self.connection.close()