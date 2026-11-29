"""Send one continuous touch through the emulator's public input API."""
import time


def swipe_path(points, port):
    import grpc
    import emulator_controller_pb2 as proto
    from google.protobuf.empty_pb2 import Empty

    with grpc.insecure_channel(f"127.0.0.1:{port}") as channel:
        send = channel.unary_unary(
            "/android.emulation.control.EmulatorController/sendTouch",
            request_serializer=proto.TouchEvent.SerializeToString,
            response_deserializer=Empty.FromString,
        )

        def finger(point, pressure):
            x, y = point
            send(proto.TouchEvent(touches=[
                proto.Touch(x=x, y=y, identifier=1, pressure=500 if pressure else 0)
            ]), timeout=5, wait_for_ready=True)

        last = points[0]
        finger(last, True)
        try:
            for x, y in points[1:]:
                start_x, start_y = last
                for step in range(1, 6):
                    time.sleep(.025)
                    last = (
                        round(start_x + (x - start_x) * step / 5),
                        round(start_y + (y - start_y) * step / 5),
                    )
                    finger(last, True)
        finally:
            finger(last, False)
