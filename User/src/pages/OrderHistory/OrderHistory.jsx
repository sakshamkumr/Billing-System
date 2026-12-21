import { useContext, useEffect, useState } from "react";
import "./OrderHistory.css";
import { fetchOrders, deleteOrder } from "../../service/OrderService";
import { AppContext } from "../../context/AppContext.jsx";

const PAGE_SIZE = 20;

const STATUS_BADGE = { COMPLETED: "bg-success", PENDING: "bg-warning text-dark", FAILED: "bg-danger" };
const STATUS_LABEL = { COMPLETED: "Paid", PENDING: "Pending", FAILED: "Failed" };

const OrderHistory = () => {
  const { auth } = useContext(AppContext);
  const isAdmin = auth.role === "ROLE_ADMIN"; // only admins see the Delete button
  const [orders, setOrders] = useState([]);
  const [loading, setLoading] = useState(true); // true only until the first response
  const [fetching, setFetching] = useState(false); // true while any page is loading
  const [error, setError] = useState("");
  const [searchInput, setSearchInput] = useState("");
  const [query, setQuery] = useState({ search: "", status: "", page: 0 });
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [reloadKey, setReloadKey] = useState(0);

  // Wait until the user stops typing (400 ms) before asking the server; go back to page 1 on a new search
  useEffect(() => {
    const timer = setTimeout(() => {
      const next = searchInput.trim();
      setQuery((q) => (q.search === next ? q : { ...q, search: next, page: 0 }));
    }, 400);
    return () => clearTimeout(timer);
  }, [searchInput]);

  // Load one page whenever the page / search changes (or after a delete)
  useEffect(() => {
    let ignore = false; // drops answers that arrive after a newer request was made
    const load = async () => {
      setFetching(true);
      setError("");
      try {
        const response = await fetchOrders(query.page, PAGE_SIZE, query.search, query.status);
        if (ignore) return;
        setOrders(response.data.content);
        setTotalPages(response.data.totalPages);
        setTotalElements(response.data.totalElements);
      } catch (err) {
        console.error(err);
        if (!ignore) setError("Could not load orders. Please try again.");
      } finally {
        if (!ignore) {
          setFetching(false);
          setLoading(false);
        }
      }
    };
    load();
    return () => {
      ignore = true;
    };
  }, [query, reloadKey]);

  const formatItems = (items) => {
    return (items || []).map((item) => `${item.name} x ${item.quantity}`).join(", ");
  };

  const formatDate = (dateString) => {
    const options = {
      year: "numeric",
      month: "short",
      day: "numeric",
      hour: "2-digit",
      minute: "2-digit",
    };
    return new Date(dateString).toLocaleDateString("en-US", options);
  };

  const handleDelete = async (orderId) => {
    if (!window.confirm("Are you sure you want to delete this order?")) return;
    try {
      await deleteOrder(orderId);
      if (orders.length === 1 && query.page > 0) {
        // that was the last row on this page: step back one page
        setQuery((q) => ({ ...q, page: q.page - 1 }));
      } else {
        setReloadKey((k) => k + 1);
      }
    } catch (err) {
      console.error(err);
      alert(err.response?.data?.message || "Failed to delete order!");
    }
  };

  if (loading) {
    return <div className="text-center py-4">Loading orders...</div>;
  }

  if (error && orders.length === 0) {
    return (
      <div className="text-center py-4">
        <p className="text-danger">{error}</p>
        <button className="btn btn-outline-dark btn-sm" onClick={() => setReloadKey((k) => k + 1)}>
          Retry
        </button>
      </div>
    );
  }

  if (orders.length === 0 && !query.search && !query.status && !searchInput.trim()) {
    return <div className="text-center py-4">No Past Orders</div>;
  }

  return (
    <div className="order-history-container">
      <h2 className="mb-2">All Orders</h2>

      {/* Search and status filter (both are applied on the server to ALL orders) */}
      <div className="d-flex gap-2 mb-3">
        <input
          type="text"
          placeholder="Search by customer name or phone or id or item ..."
          className="form-control"
          value={searchInput}
          onChange={(e) => setSearchInput(e.target.value)}
        />
        <select
          className="form-select w-auto"
          value={query.status}
          onChange={(e) => setQuery((q) => ({ ...q, status: e.target.value, page: 0 }))}
        >
          <option value="">All</option>
          <option value="COMPLETED">Paid</option>
          <option value="PENDING">Pending</option>
          <option value="FAILED">Failed</option>
        </select>
      </div>

      {error && <div className="alert alert-danger py-2">{error}</div>}

      <div className="table-wrapper" style={{ opacity: fetching ? 0.6 : 1 }}>
        <table className="table table-striped table-hover">
          <thead className="table-dark sticky-header">
            <tr>
              <th>Order Id</th>
              <th>Customer</th>
              <th>Items</th>
              <th>Total</th>
              <th>Payment</th>
              <th>Status</th>
              <th>Date</th>
              <th>Action</th>
            </tr>
          </thead>
          <tbody>
            {orders.map((order) => (
              <tr key={order.orderId}>
                <td>{order.orderId}</td>
                <td>
                  {order.customerName} <br />
                  <small className="text-muted">{order.phoneNumber}</small>
                </td>
                <td>{formatItems(order.items)}</td>
                <td>₹{order.grandTotal}</td>
                <td>{order.paymentMethod}</td>
                <td>
                  <span
                    className={`badge ${STATUS_BADGE[order.paymentDetails?.status] || "bg-warning text-dark"}`}
                  >
                    {STATUS_LABEL[order.paymentDetails?.status] || "Pending"}
                  </span>
                </td>
                <td>{formatDate(order.createdAt)}</td>
                <td>
                  {isAdmin && order.paymentDetails?.status !== "COMPLETED" ? (
                    <button
                      className="btn btn-sm btn-danger"
                      onClick={() => handleDelete(order.orderId)}
                    >
                      Delete
                    </button>
                  ) : (
                    <span className="text-muted">-</span>
                  )}
                </td>
              </tr>
            ))}

            {orders.length === 0 && (
              <tr>
                <td colSpan="8" className="text-center text-muted">
                  No orders found
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      {/* Pagination */}
      <div className="d-flex justify-content-between align-items-center mt-3">
        <small className="text-muted">
          {totalElements} {totalElements === 1 ? "order" : "orders"} · Page {query.page + 1} of{" "}
          {Math.max(totalPages, 1)}
        </small>
        <div className="btn-group">
          <button
            className="btn btn-outline-secondary btn-sm"
            disabled={query.page === 0 || fetching}
            onClick={() => setQuery((q) => ({ ...q, page: q.page - 1 }))}
          >
            Previous
          </button>
          <button
            className="btn btn-outline-secondary btn-sm"
            disabled={query.page + 1 >= totalPages || fetching}
            onClick={() => setQuery((q) => ({ ...q, page: q.page + 1 }))}
          >
            Next
          </button>
        </div>
      </div>
    </div>
  );
};

export default OrderHistory;
