package securecloud.network;

import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;
import org.cloudbus.cloudsim.Log;
import org.cloudbus.cloudsim.NetworkTopology;
import org.cloudbus.cloudsim.network.DelayMatrix_Float;
import org.cloudbus.cloudsim.network.GraphReaderBrite;
import org.cloudbus.cloudsim.network.TopologicalGraph;
import org.cloudbus.cloudsim.network.TopologicalLink;
import securecloud.config.SecureCloudConfig;

/**
 * Configures the 7-node, 6-edge SecureCloud network topology inside CloudSim Network
 * using the BRITE topology file (resources/securecloud_topology.brite).
 *
 * Architectural & CloudSim 3.0.3 Mapping Notes:
 *   - In standard CloudSim 3.0.3, NetworkTopology.mapNode(entityId, briteNodeId) maps
 *     SimEntity instances 1-to-1 to BRITE nodes. Physical Hosts are not SimEntity objects,
 *     and all 4 Hosts must remain inside one Datacenter (SecureCloud_DC) so FirstFit,
 *     BestFit, and WorstFit VM allocation policies can operate across all 4 Hosts.
 *   - Therefore, SecureCloud_Broker maps to Node 0 (Core Router) and SecureCloud_DC maps
 *     to Node 3 (Web Hosting Server / primary Datacenter entry point, base delay = 3.00).
 *   - To faithfully reflect the exact BRITE latencies of all 4 services (Nodes 3, 4, 5, 6),
 *     TopologySetup also computes the all-pairs DelayMatrix and bottleneck link bandwidths
 *     directly from the BRITE graph so ServiceAwareBroker applies each service's exact
 *     differential BRITE path delay upon Cloudlet submission:
 *       * Secure Web Hosting (Node 3): 0 -> 1 -> 3 | Delay = 3.0 ms | Bottleneck BW = 1,000 Mbps
 *       * Isolated VPS       (Node 4): 0 -> 1 -> 4 | Delay = 3.0 ms | Bottleneck BW = 1,000 Mbps
 *       * Firewall & IDS/WAF (Node 5): 0 -> 2 -> 5 | Delay = 3.5 ms | Bottleneck BW = 2,000 Mbps
 *       * Encrypted Backup   (Node 6): 0 -> 2 -> 6 | Delay = 5.0 ms | Bottleneck BW = 2,000 Mbps
 *   - Honesty Note on Bandwidth: Standard CloudSim 3.0.3 applies DelayMatrix latencies to
 *     event timestamps, whereas BRITE link bandwidth values are topological properties
 *     (stored in NetworkTopology.bwMatrix) and do not perform packet-level congestion throttling.
 */
public class TopologySetup {

    private static TopologicalGraph briteGraph;
    private static DelayMatrix_Float briteDelayMatrix;

    /**
     * Builds the SecureCloud BRITE topology, verifies it loaded properly, and maps
     * Broker -> Node 0 (Core Router) and Datacenter -> Node 3 (Primary DC Entry).
     *
     * @param brokerId     CloudSim entity ID of the DatacenterBroker
     * @param datacenterId CloudSim entity ID of the Datacenter
     * @param verbose      If true, prints full network verification table to Console
     * @throws IOException if the BRITE topology file cannot be read or enabled
     */
    public static void configureNetwork(int brokerId, int datacenterId, boolean verbose) throws IOException {
        NetworkTopology.buildNetworkTopology(SecureCloudConfig.BRITE_TOPOLOGY_PATH);
        if (!NetworkTopology.isNetworkEnabled()) {
            throw new IOException("Failed to enable CloudSim NetworkTopology from: "
                    + SecureCloudConfig.BRITE_TOPOLOGY_PATH);
        }

        // Parse the same BRITE file to expose exact per-service shortest-path delays & bottleneck BWs
        GraphReaderBrite reader = new GraphReaderBrite();
        briteGraph = reader.readGraphFile(SecureCloudConfig.BRITE_TOPOLOGY_PATH);
        briteDelayMatrix = new DelayMatrix_Float(briteGraph, false);

        // Map CloudSim SimEntities to BRITE nodes
        NetworkTopology.mapNode(brokerId, SecureCloudConfig.NODE_CORE_ROUTER);
        NetworkTopology.mapNode(datacenterId, SecureCloudConfig.NODE_WEB_SERVER);

        if (verbose) {
            double baseDelay = NetworkTopology.getDelay(brokerId, datacenterId);
            Log.printLine("------------------------------------------------------------------------");
            Log.printLine("[NetworkTopology] SecureCloud Network Initialized Successfully");
            Log.printLine("  Topology File     : " + SecureCloudConfig.BRITE_TOPOLOGY_PATH);
            Log.printLine("  Graph Size        : " + briteGraph.getNumberOfNodes() + " Nodes, "
                    + briteGraph.getNumberOfLinks() + " Edges (BRITE Edges 1..6)");
            Log.printLine("  Broker Entity ID  : " + brokerId + " -> Mapped to Node 0 (Core Router)");
            Log.printLine("  Datacenter ID     : " + datacenterId + " -> Mapped to Node 3 (Primary DC Entry)");
            Log.printLine("  Network Enabled   : " + NetworkTopology.isNetworkEnabled());
            Log.printLine(String.format(Locale.US,
                    "  Base Broker<->DC  : %.2f (Node 0 -> Node 1 -> Node 3)", baseDelay));
            Log.printLine("  Per-Service BRITE Routing Verification (applied by ServiceAwareBroker):");
            printServicePath("Secure Web Hosting", SecureCloudConfig.NODE_WEB_SERVER, baseDelay);
            printServicePath("Isolated VPS", SecureCloudConfig.NODE_VPS_SERVER, baseDelay);
            printServicePath("Firewall & IDS/WAF", SecureCloudConfig.NODE_SECURITY_SERVER, baseDelay);
            printServicePath("Encrypted Backup", SecureCloudConfig.NODE_BACKUP_SERVER, baseDelay);
            Log.printLine("  Note: BRITE link delays are actively enforced on Cloudlet submissions;");
            Log.printLine("        BRITE bandwidths are modeled topologically (no packet-level throttling in CloudSim 3.0.3).");
            Log.printLine("------------------------------------------------------------------------");
        }
    }

    private static void printServicePath(String serviceName, int targetNode, double baseDelay) {
        double delay = getBritePathDelay(SecureCloudConfig.NODE_CORE_ROUTER, targetNode);
        double extra = Math.max(0.0, delay - baseDelay);
        double bw = getAccessLinkBandwidth(targetNode);
        Log.printLine(String.format(Locale.US,
                "    - %-20s -> Node %d | BRITE Delay: %4.1f ms (+%.1f extra) | Access BW: %,.0f Mbps",
                serviceName, targetNode, delay, extra, bw));
    }

    /**
     * Returns the shortest-path BRITE delay between two BRITE node IDs.
     */
    public static double getBritePathDelay(int srcBriteNode, int dstBriteNode) {
        if (briteDelayMatrix == null) {
            return 0.0;
        }
        return briteDelayMatrix.getDelay(srcBriteNode, dstBriteNode);
    }

    /**
     * Returns the differential BRITE latency for a given Cloudlet's target server node
     * relative to the base Datacenter mapping (Node 3).
     */
    public static double getServiceExtraDelay(int cloudletId) {
        int targetNode = SecureCloudConfig.getServerNodeForCloudlet(cloudletId);
        double serviceDelay = getBritePathDelay(SecureCloudConfig.NODE_CORE_ROUTER, targetNode);
        double baseDelay = getBritePathDelay(SecureCloudConfig.NODE_CORE_ROUTER, SecureCloudConfig.NODE_WEB_SERVER);
        return Math.max(0.0, serviceDelay - baseDelay);
    }

    /**
     * Returns the access link bandwidth (Mbps) connected to a server node from the BRITE graph.
     */
    public static double getAccessLinkBandwidth(int serverNodeId) {
        if (briteGraph == null) {
            return 0.0;
        }
        Iterator<TopologicalLink> it = briteGraph.getLinkIterator();
        while (it.hasNext()) {
            TopologicalLink link = it.next();
            if (link.getSrcNodeID() == serverNodeId || link.getDestNodeID() == serverNodeId) {
                return link.getLinkBw();
            }
        }
        return 0.0;
    }
}
