package securecloud.config;

/**
 * Centralized configuration for the SecureCloud CloudSim 3.0.3 simulation.
 * Defines company services, Datacenter characteristics, Host specs,
 * 3 VM configuration tiers, 50 Cloudlet workloads, and simulation pricing assumptions.
 */
public final class SecureCloudConfig {

    private SecureCloudConfig() {}

    // ===== Company & Datacenter Metadata =====
    public static final String COMPANY_NAME = "SecureCloud";
    public static final String DATACENTER_NAME = "SecureCloud_DC";
    public static final String ARCH = "x86";
    public static final String OS = "Linux";
    public static final String VMM = "Xen";
    public static final double TIME_ZONE = 3.0; // UTC+3

    // ===== CloudSim Cost Rates (Simulation Pricing Assumptions in USD) =====
    // NOTE: These unit prices are financial modeling assumptions selected for
    // comparative cost analysis inside CloudSim (not commercial vendor tariffs).
    public static final double COST_PER_SECOND = 0.05;     // $ per PE-second of CPU execution
    public static final double COST_PER_MEM = 0.005;       // $ per MB of provisioned RAM
    public static final double COST_PER_STORAGE = 0.0005;  // $ per MB of provisioned Storage
    public static final double COST_PER_BW = 0.002;        // $ per Mbps of provisioned Bandwidth

    // ===== Physical Hosts (4 Hosts inside SecureCloud_DC) =====
    public static final int NUM_HOSTS = 4;
    public static final int HOST_PES = 4;
    public static final int HOST_PE_MIPS = 4000;           // 4 x 4,000 = 16,000 MIPS per Host
    public static final int HOST_RAM_MB = 16384;           // 16 GB RAM
    public static final long HOST_STORAGE_MB = 1000000L;   // 1 TB Storage
    public static final int HOST_BW_MBPS = 10000;          // 10 Gbps

    // ===== VM Configurations (10 VMs across 3 Tiers) =====
    // Tier A: Standard (4 VMs: IDs 0..3) - Web Hosting & routine requests
    public static final int VM_STANDARD_COUNT = 4;
    public static final int VM_STANDARD_PES = 1;
    public static final int VM_STANDARD_MIPS = 1000;
    public static final int VM_STANDARD_RAM = 1024;
    public static final long VM_STANDARD_STORAGE = 20000L;
    public static final long VM_STANDARD_BW = 1000L;

    // Tier B: Secure-Pro (4 VMs: IDs 4..7) - Isolated VPS & WAF/IDS
    public static final int VM_PRO_COUNT = 4;
    public static final int VM_PRO_PES = 2;
    public static final int VM_PRO_MIPS = 2000;
    public static final int VM_PRO_RAM = 2048;
    public static final long VM_PRO_STORAGE = 50000L;
    public static final long VM_PRO_BW = 2000L;

    // Tier C: High-Backup (2 VMs: IDs 8..9) - Encrypted Backup & Heavy Crypto
    public static final int VM_BACKUP_COUNT = 2;
    public static final int VM_BACKUP_PES = 4;
    public static final int VM_BACKUP_MIPS = 2500;
    public static final int VM_BACKUP_RAM = 4096;
    public static final long VM_BACKUP_STORAGE = 150000L;
    public static final long VM_BACKUP_BW = 4000L;

    public static final int TOTAL_VMS = VM_STANDARD_COUNT + VM_PRO_COUNT + VM_BACKUP_COUNT;

    // ===== Cloudlet Workloads (50 Cloudlets across 4 Services) =====
    public static final int CLOUDLETS_WEB_HOSTING = 15;      // Secure Web Hosting (IDs 0..14)
    public static final int CLOUDLETS_ISOLATED_VPS = 15;     // Isolated VPS (IDs 15..29)
    public static final int CLOUDLETS_ENCRYPTED_BACKUP = 10; // Encrypted Backup (IDs 30..39)
    public static final int CLOUDLETS_FIREWALL_IDS = 10;     // Cloud Firewall & IDS/WAF (IDs 40..49)
    public static final int TOTAL_CLOUDLETS =
            CLOUDLETS_WEB_HOSTING + CLOUDLETS_ISOLATED_VPS
            + CLOUDLETS_ENCRYPTED_BACKUP + CLOUDLETS_FIREWALL_IDS;

    // ===== Network Topology Constants (Logical Architectural Roles) =====
    // In BRITE format all 7 nodes use RT_NODE; Router/Switch/Server are architectural labels.
    public static final String BRITE_TOPOLOGY_PATH = "resources/securecloud_topology.brite";
    public static final int NODE_CORE_ROUTER = 0;      // Router: Core Router (Broker Gateway)
    public static final int NODE_SWITCH_A = 1;         // Switch: Switch A (Web & VPS)
    public static final int NODE_SWITCH_B = 2;         // Switch: Switch B (Security & Backup)
    public static final int NODE_WEB_SERVER = 3;       // Server: Web Hosting Server (DC Entry)
    public static final int NODE_VPS_SERVER = 4;       // Server: VPS Server
    public static final int NODE_SECURITY_SERVER = 5;  // Server: Security Server (IDS/WAF)
    public static final int NODE_BACKUP_SERVER = 6;    // Server: Backup Server

    /**
     * Returns the VM tier name given a VM ID (0..9).
     */
    public static String getVmTierName(int vmId) {
        if (vmId < VM_STANDARD_COUNT) {
            return "Standard";
        } else if (vmId < VM_STANDARD_COUNT + VM_PRO_COUNT) {
            return "Secure-Pro";
        } else {
            return "High-Backup";
        }
    }

    /**
     * Returns the service name for a given Cloudlet ID (0..49).
     */
    public static String getServiceNameForCloudlet(int cloudletId) {
        if (cloudletId < CLOUDLETS_WEB_HOSTING) {
            return "Secure Web Hosting";
        } else if (cloudletId < CLOUDLETS_WEB_HOSTING + CLOUDLETS_ISOLATED_VPS) {
            return "Isolated VPS";
        } else if (cloudletId < CLOUDLETS_WEB_HOSTING + CLOUDLETS_ISOLATED_VPS + CLOUDLETS_ENCRYPTED_BACKUP) {
            return "Encrypted Backup";
        } else {
            return "Cloud Firewall & IDS/WAF";
        }
    }

    /**
     * Returns the architectural BRITE Server Node ID (3..6) corresponding to a Cloudlet's service.
     */
    public static int getServerNodeForCloudlet(int cloudletId) {
        if (cloudletId < CLOUDLETS_WEB_HOSTING) {
            return NODE_WEB_SERVER;       // Node 3: Web Hosting Server
        } else if (cloudletId < CLOUDLETS_WEB_HOSTING + CLOUDLETS_ISOLATED_VPS) {
            return NODE_VPS_SERVER;       // Node 4: VPS Server
        } else if (cloudletId < CLOUDLETS_WEB_HOSTING + CLOUDLETS_ISOLATED_VPS + CLOUDLETS_ENCRYPTED_BACKUP) {
            return NODE_BACKUP_SERVER;    // Node 6: Backup Server
        } else {
            return NODE_SECURITY_SERVER;  // Node 5: Security Server (Firewall/IDS/WAF)
        }
    }
}
