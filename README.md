# RadiCall
This is an online P2P video/audio call application written in java and android views framework.
The main protocol used for real-time communication is webRTC.
Currently this application developed based on this signaling server implementation:

The main purpose of a signaling server is for initial handshake between two peers before the actual 
media transformation during a call, but this server also acts as a very light-weight backend service
which is used for user management and event-driven signaling and call management.

The current implementation doesn't support Rooms (Many-to-Many calls) as it needs a SFU server in between,
which should be an updated version of the current signaling-server implementation to don't break the other functionalities.

The current implementation correctly supports local or remote network calls, mean that the two users
from completely different networks can call to each other if they are connected to the same signaling server.
this is mather of STUN server, which is completely configurable in this application by the user.

The other gain of the implementation is the support of TURN server, which also is configurable through settings.
A TURN server makes it possible for two users behind NATed networks to call each other,
as the NAT sometimes makes it impossible to establish a direct connection between two hosts 
in two different networks, TURN server works as a relay/pipe in between to flow data between two peers.

The connection between application and the signaling server is established with SocketIO library which is an application layer protocol.
After a successful connection with the server, client emits a register event which stores the user data in the server, and triggers a 
user_update event which is broadcasted to all the clients and contains the list of users available in the server.

Each client now has a complete list of all the other clients, so it can start to make a call with anyone who is online.


