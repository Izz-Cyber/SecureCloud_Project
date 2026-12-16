package securecloud.policies;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.cloudbus.cloudsim.Host;
import org.cloudbus.cloudsim.Vm;
import org.cloudbus.cloudsim.VmAllocationPolicy;

/**
 * Worst-Fit VM Allocation Policy (Static Initial Placement):
 * Evaluates all suitable physical hosts and selects the host that leaves the
 * MAXIMUM remaining available MIPS after allocation, spreading VMs evenly
 * across all hosts to maximize load balancing and fault isolation.
 *
 * Note: This is a static placement policy; optimizeAllocation() returns null
 * because dynamic live VM migration is outside the scope of this project.
 */
public class VmAllocationPolicyWorstFit extends VmAllocationPolicy {

    private final Map<String, Host> vmTable = new HashMap<>();
    private final Map<Integer, Integer> allocationHistory = new HashMap<>();

    public VmAllocationPolicyWorstFit(List<? extends Host> list) {
        super(list);
    }

    /**
     * Returns an unmodifiable view of VM-to-Host allocation history preserved
     * even after VMs are destroyed at simulation end.
     */
    public Map<Integer, Integer> getAllocationHistory() {
        return Collections.unmodifiableMap(allocationHistory);
    }

    @Override
    public boolean allocateHostForVm(Vm vm) {
        if (vmTable.containsKey(vm.getUid())) {
            return true;
        }
        Host worstHost = null;
        double maxRemainingMips = -1.0;
        double vmTotalMips = vm.getMips() * vm.getNumberOfPes();

        for (Host host : getHostList()) {
            if (host.isSuitableForVm(vm)) {
                double remainingMips = host.getAvailableMips() - vmTotalMips;
                if (remainingMips >= 0 && remainingMips > maxRemainingMips) {
                    maxRemainingMips = remainingMips;
                    worstHost = host;
                }
            }
        }

        if (worstHost != null && worstHost.vmCreate(vm)) {
            vmTable.put(vm.getUid(), worstHost);
            allocationHistory.put(vm.getId(), worstHost.getId());
            return true;
        }
        return false;
    }

    @Override
    public boolean allocateHostForVm(Vm vm, Host host) {
        if (host != null && host.vmCreate(vm)) {
            vmTable.put(vm.getUid(), host);
            allocationHistory.put(vm.getId(), host.getId());
            return true;
        }
        return false;
    }

    /**
     * Dynamic VM migration is not performed by static Worst-Fit placement.
     * Returning null instructs CloudSim Datacenter to skip migration checks.
     */
    @Override
    public List<Map<String, Object>> optimizeAllocation(List<? extends Vm> vmList) {
        return null;
    }

    @Override
    public void deallocateHostForVm(Vm vm) {
        Host host = vmTable.remove(vm.getUid());
        if (host != null) {
            host.vmDestroy(vm);
        }
    }

    @Override
    public Host getHost(Vm vm) {
        return vmTable.get(vm.getUid());
    }

    @Override
    public Host getHost(int vmId, int userId) {
        return vmTable.get(Vm.getUid(userId, vmId));
    }
}
