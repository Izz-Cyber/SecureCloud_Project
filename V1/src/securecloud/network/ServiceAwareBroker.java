package securecloud.network;

import org.cloudbus.cloudsim.Cloudlet;
import org.cloudbus.cloudsim.DatacenterBroker;
import org.cloudbus.cloudsim.Log;
import org.cloudbus.cloudsim.Vm;
import org.cloudbus.cloudsim.core.CloudSim;
import org.cloudbus.cloudsim.core.CloudSimTags;
import org.cloudbus.cloudsim.lists.VmList;

/**
 * Service-aware CloudSim DatacenterBroker that enforces each SecureCloud service's
 * exact BRITE network path delay (Nodes 3, 4, 5, 6) when submitting Cloudlets to
 * the unified SecureCloud_DC Datacenter (mapped to Node 3).
 *
 * Because SimEntity.send(dcId, extraDelay, ...) automatically adds the base
 * NetworkTopology delay (Node 0 -> Node 3 = 3.0), passing extraDelay =
 * (serviceBriteDelay - baseBriteDelay) makes every Cloudlet experience its true
 * BRITE path latency:
 *   - Secure Web Hosting (Node 3): 3.0 + 0.0 = 3.0
 *   - Isolated VPS       (Node 4): 3.0 + 0.0 = 3.0
 *   - Firewall & IDS/WAF (Node 5): 3.0 + 0.5 = 3.5
 *   - Encrypted Backup   (Node 6): 3.0 + 2.0 = 5.0
 */
public class ServiceAwareBroker extends DatacenterBroker {

    public ServiceAwareBroker(String name) throws Exception {
        super(name);
    }

    @Override
    protected void submitCloudlets() {
        int vmIndex = 0;
        for (Cloudlet cloudlet : getCloudletList()) {
            Vm vm;
            if (cloudlet.getVmId() == -1) {
                vm = getVmsCreatedList().get(vmIndex);
            } else {
                vm = VmList.getById(getVmsCreatedList(), cloudlet.getVmId());
                if (vm == null) {
                    Log.printLine(CloudSim.clock() + ": " + getName() + ": Postponing execution of cloudlet "
                            + cloudlet.getCloudletId() + ": bound VM not available");
                    continue;
                }
            }

            double extraDelay = TopologySetup.getServiceExtraDelay(cloudlet.getCloudletId());
            int datacenterId = getVmsToDatacentersMap().get(vm.getId());

            Log.printLine(CloudSim.clock() + ": " + getName() + ": Sending cloudlet "
                    + cloudlet.getCloudletId() + " to VM #" + vm.getId()
                    + (extraDelay > 0.0 ? " (service BRITE extra delay +" + extraDelay + ")" : ""));

            cloudlet.setVmId(vm.getId());
            send(datacenterId, extraDelay, CloudSimTags.CLOUDLET_SUBMIT, cloudlet);
            cloudletsSubmitted++;
            vmIndex = (vmIndex + 1) % getVmsCreatedList().size();
            getCloudletSubmittedList().add(cloudlet);
        }

        for (Cloudlet cloudlet : getCloudletSubmittedList()) {
            getCloudletList().remove(cloudlet);
        }
    }
}
